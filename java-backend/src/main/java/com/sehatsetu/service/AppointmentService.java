package com.sehatsetu.service;

import com.sehatsetu.exception.BadRequestException;
import com.sehatsetu.exception.ForbiddenException;
import com.sehatsetu.exception.UnauthorizedException;
import com.sehatsetu.repository.AppointmentRepository;
import com.sehatsetu.repository.DoctorRepository;
import com.sehatsetu.repository.NotificationRepository;
import com.sehatsetu.util.JwtUtil;
import com.sehatsetu.util.ValidationUtil;
import io.jsonwebtoken.Claims;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Business logic for appointment booking, double-booking prevention, rescheduling, cancellation, and status state machine.
 */
@Service
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final NotificationRepository notificationRepository;
    private final ReminderService reminderService;

    public AppointmentService(AppointmentRepository appointmentRepository,
                              DoctorRepository doctorRepository,
                              NotificationRepository notificationRepository,
                              ReminderService reminderService) {
        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.notificationRepository = notificationRepository;
        this.reminderService = reminderService;
    }

    private boolean ownsAppointment(Claims claims, Map<String, Object> apt) {
        if ("ADMIN".equalsIgnoreCase((String) claims.get("role"))) {
            return true;
        }
        long uid = ((Number) claims.get("user_id")).longValue();
        return uid == ((Number) apt.get("patient_id")).longValue();
    }

    @Transactional
    public Map<String, Object> bookAppointment(String authHeader, Map<String, Object> req) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized access. Please login as a patient.");
        }

        Long patientId = claims.get("user_id", Long.class);
        Long doctorId = ValidationUtil.extractLong(req, "doctor_id");
        String appointmentDate = req != null ? (String) req.get("appointment_date") : null;
        String appointmentTime = req != null ? (String) req.get("appointment_time") : null;

        if (doctorId == null) {
            throw new BadRequestException("doctor_id is required.");
        }

        LocalDate localDate = ValidationUtil.parseDate(appointmentDate, "Invalid date or time format. Expected YYYY-MM-DD and HH:mm.");
        LocalTime localTime = ValidationUtil.parseTime(appointmentTime, "Invalid date or time format. Expected YYYY-MM-DD and HH:mm.");

        LocalDate todayIST = LocalDate.now(ValidationUtil.IST);
        LocalTime nowIST = LocalTime.now(ValidationUtil.IST);

        if (localDate.isBefore(todayIST) || (localDate.equals(todayIST) && localTime.isBefore(nowIST))) {
            throw new BadRequestException("Cannot book appointments for past dates or time slots.");
        }

        if (doctorRepository.isDateBlocked(doctorId, appointmentDate)) {
            throw new BadRequestException("Doctor is unavailable on this date (Blocked Date / Leave).");
        }

        String rawMode = "IN_CLINIC";
        if (req.get("consultation_type") != null) {
            rawMode = String.valueOf(req.get("consultation_type"));
        } else if (req.get("mode") != null) {
            rawMode = String.valueOf(req.get("mode"));
        }

        String mode = (rawMode.equalsIgnoreCase("video") || rawMode.equalsIgnoreCase("online") || rawMode.equalsIgnoreCase("Video Consult"))
                ? "VIDEO"
                : "IN_CLINIC";
        String reason = req.get("reason_for_visit") != null ? String.valueOf(req.get("reason_for_visit")) : "General Consultation";

        Long clinicId = doctorRepository.findClinicIdByDoctorId(doctorId);
        if (clinicId == null) {
            throw new BadRequestException("Selected doctor not found.");
        }

        if (appointmentRepository.existsActiveCollision(doctorId, appointmentDate, appointmentTime, null)) {
            throw new BadRequestException("This slot has already been booked. Please select another time slot.");
        }

        String refCode = "SS-APT-" + appointmentDate.replace("-", "") + "-" + ThreadLocalRandom.current().nextInt(1000, 10000);
        Long aptId = appointmentRepository.insertAppointment(refCode, patientId, doctorId, clinicId, appointmentDate, appointmentTime, mode, reason);

        notificationRepository.createNotification(
                patientId,
                "Appointment Booked Successfully!",
                "Your appointment (Ref: " + refCode + ") on " + ValidationUtil.formatDateIST(appointmentDate) + " at " + ValidationUtil.formatTime12h(appointmentTime) + " has been confirmed.",
                "APPOINTMENT",
                "/patient/appointments"
        );

        // Automatically schedule an appointment reminder
        reminderService.scheduleOrRefreshReminderForAppointment(aptId);

        Map<String, Object> aptMap = Map.of(
                "id", aptId,
                "reference_code", refCode,
                "reference_id", refCode,
                "patient_id", patientId,
                "doctor_id", doctorId,
                "appointment_date", appointmentDate,
                "appointment_time", appointmentTime,
                "status", "SCHEDULED"
        );

        return Map.of(
                "success", true,
                "message", "Appointment booked successfully!",
                "appointment", aptMap,
                "appointment_id", aptId,
                "reference_code", refCode,
                "reference_id", refCode,
                "appointment_date", appointmentDate,
                "appointment_time", appointmentTime
        );
    }

    @Transactional
    public Map<String, Object> rescheduleAppointment(String authHeader, Long pathAptId, Map<String, Object> req) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }

        Long aptId = pathAptId != null ? pathAptId : ValidationUtil.extractLong(req, "appointment_id");
        if (aptId == null) {
            throw new BadRequestException("Appointment ID is required.");
        }

        String newDate = req.containsKey("appointment_date") ? (String) req.get("appointment_date") : (String) req.get("new_date");
        String newTime = req.containsKey("appointment_time") ? (String) req.get("appointment_time") : (String) req.get("new_time");

        LocalDate localDate = ValidationUtil.parseDate(newDate, "Invalid new date or time format. Expected YYYY-MM-DD and HH:mm.");
        LocalTime localTime = ValidationUtil.parseTime(newTime, "Invalid new date or time format. Expected YYYY-MM-DD and HH:mm.");

        LocalDate todayIST = LocalDate.now(ValidationUtil.IST);
        LocalTime nowIST = LocalTime.now(ValidationUtil.IST);

        if (localDate.isBefore(todayIST) || (localDate.equals(todayIST) && localTime.isBefore(nowIST))) {
            throw new BadRequestException("Cannot reschedule to a past date or time slot.");
        }

        List<Map<String, Object>> apts = appointmentRepository.findById(aptId);
        if (apts.isEmpty()) {
            throw new BadRequestException("Appointment not found.");
        }

        Map<String, Object> targetApt = apts.get(0);
        if (!ownsAppointment(claims, targetApt)) {
            throw new ForbiddenException("You can only reschedule your own appointments.");
        }

        String currentStatus = (String) targetApt.get("status");
        if ("CANCELLED".equalsIgnoreCase(currentStatus) || "COMPLETED".equalsIgnoreCase(currentStatus)) {
            throw new BadRequestException("Cannot reschedule an appointment that is " + currentStatus.toLowerCase() + ".");
        }

        Long docId = ((Number) targetApt.get("doctor_id")).longValue();
        if (doctorRepository.isDateBlocked(docId, newDate)) {
            throw new BadRequestException("Target date is blocked by the doctor for leave/holiday.");
        }

        if (appointmentRepository.existsActiveCollision(docId, newDate, newTime, aptId)) {
            throw new BadRequestException("The target slot is already booked. Please choose another slot.");
        }

        appointmentRepository.updateScheduleSlot(aptId, newDate, newTime);
        reminderService.scheduleOrRefreshReminderForAppointment(aptId);

        return Map.of("success", true, "message", "Appointment rescheduled successfully to " + newDate + " " + newTime + ".");
    }

    @Transactional
    public Map<String, Object> cancelAppointment(String authHeader, Long pathAptId, Map<String, Object> req) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }

        Long aptId = pathAptId != null ? pathAptId : ValidationUtil.extractLong(req, "appointment_id");
        if (aptId == null) {
            throw new BadRequestException("Appointment ID is required.");
        }

        String reason = (req != null && req.get("cancellation_reason") != null)
                ? String.valueOf(req.get("cancellation_reason"))
                : ((req != null && req.get("reason") != null) ? String.valueOf(req.get("reason")) : "Cancelled by user");

        List<Map<String, Object>> apts = appointmentRepository.findById(aptId);
        if (apts.isEmpty()) {
            throw new BadRequestException("Appointment not found.");
        }
        if (!ownsAppointment(claims, apts.get(0))) {
            throw new ForbiddenException("You can only cancel your own appointments.");
        }

        appointmentRepository.cancelAppointment(aptId, reason);
        reminderService.dismissReminderForAppointment(aptId);

        return Map.of("success", true, "message", "Appointment cancelled successfully.");
    }

    @Transactional
    public Map<String, Object> updateAppointmentStatus(String authHeader, Long pathAptId, Map<String, Object> req) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }

        Long aptId = pathAptId != null ? pathAptId : ValidationUtil.extractLong(req, "appointment_id");
        String status = req != null ? (String) req.get("status") : null;
        if (aptId == null || status == null || status.isBlank()) {
            throw new BadRequestException("Appointment ID and status are required.");
        }

        List<Map<String, Object>> existing = appointmentRepository.findById(aptId);
        if (existing.isEmpty()) {
            throw new BadRequestException("Appointment not found.");
        }

        String currentStatus = (String) existing.get(0).get("status");
        String callerRole = (String) claims.get("role");

        if ("PATIENT".equalsIgnoreCase(callerRole)) {
            throw new ForbiddenException("Only doctors and admins can update appointment status.");
        }
        if ("DOCTOR".equalsIgnoreCase(callerRole)) {
            Long docId = doctorRepository.findDoctorIdByUserId(((Number) claims.get("user_id")).longValue());
            long aptDocId = ((Number) existing.get(0).get("doctor_id")).longValue();
            if (docId == null || docId != aptDocId) {
                throw new ForbiddenException("You can only update the status of your own appointments.");
            }
        }

        String normalizedStatus = normalizeStatus(status);
        if ("COMPLETED".equalsIgnoreCase(currentStatus) && !"COMPLETED".equalsIgnoreCase(normalizedStatus)) {
            throw new BadRequestException("Invalid status transition: Completed appointments cannot be reverted to " + normalizedStatus + ".");
        }
        if ("CANCELLED".equalsIgnoreCase(currentStatus) && !"CANCELLED".equalsIgnoreCase(normalizedStatus)) {
            throw new BadRequestException("Invalid status transition: Cancelled appointments cannot be changed to " + normalizedStatus + ".");
        }

        appointmentRepository.updateStatus(aptId, normalizedStatus);
        if ("COMPLETED".equalsIgnoreCase(normalizedStatus) || "CANCELLED".equalsIgnoreCase(normalizedStatus) || "NO_SHOW".equalsIgnoreCase(normalizedStatus)) {
            reminderService.dismissReminderForAppointment(aptId);
        }

        return Map.of("success", true, "message", "Appointment status updated to " + normalizedStatus);
    }

    public List<Map<String, Object>> getMyAppointments(String authHeader, String tab) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }

        Long userId = claims.get("user_id", Long.class);
        String role = (String) claims.get("role");

        List<Map<String, Object>> rawList;
        if ("PATIENT".equalsIgnoreCase(role)) {
            rawList = appointmentRepository.findPatientAppointments(userId);
        } else if ("DOCTOR".equalsIgnoreCase(role)) {
            Long docId = doctorRepository.findDoctorIdByUserId(userId);
            rawList = docId != null ? appointmentRepository.findDoctorAppointments(docId) : List.of();
        } else {
            rawList = List.of();
        }

        List<Map<String, Object>> formatted = new ArrayList<>();
        for (Map<String, Object> row : rawList) {
            String rawStatus = (String) row.get("status");
            if (!matchesTabFilter(rawStatus, tab)) {
                continue;
            }

            Map<String, Object> map = new HashMap<>(row);
            String displayStatus = "SCHEDULED".equalsIgnoreCase(rawStatus) ? "Confirmed" :
                    ("COMPLETED".equalsIgnoreCase(rawStatus) ? "Completed" :
                    ("CANCELLED".equalsIgnoreCase(rawStatus) ? "Cancelled" : rawStatus));

            String mode = (String) map.get("mode");
            String consultType = "VIDEO".equalsIgnoreCase(mode) ? "Video Consult" : "In-Clinic";

            map.put("reference_id", map.get("reference_code"));
            map.put("speciality", map.get("speciality_name"));
            map.put("hospital_clinic", map.get("clinic_name"));
            map.put("consultation_type", consultType);
            map.put("status", displayStatus);
            map.put("appointment_date_formatted", ValidationUtil.formatDateIST((String) map.get("appointment_date")));
            map.put("appointment_time_12h", ValidationUtil.formatTime12h((String) map.get("appointment_time")));

            formatted.add(map);
        }

        return formatted;
    }

    private boolean matchesTabFilter(String rawStatus, String tab) {
        if (tab == null || tab.isBlank() || "all".equalsIgnoreCase(tab)) {
            return true;
        }
        String t = tab.trim().toLowerCase();
        if ("upcoming".equals(t)) {
            return "SCHEDULED".equalsIgnoreCase(rawStatus);
        }
        if ("completed".equals(t)) {
            return "COMPLETED".equalsIgnoreCase(rawStatus);
        }
        if ("cancelled".equals(t)) {
            return "CANCELLED".equalsIgnoreCase(rawStatus) || "REJECTED".equalsIgnoreCase(rawStatus);
        }
        return true;
    }

    private String normalizeStatus(String status) {
        String s = status.trim().toUpperCase();
        if (s.contains("CONFIRM") || s.contains("SCHEDULE")) return "SCHEDULED";
        if (s.contains("COMPLETE")) return "COMPLETED";
        if (s.contains("CANCEL") || s.contains("REJECT")) return "CANCELLED";
        if (s.contains("NO SHOW") || s.contains("NOSHOW") || s.contains("NO_SHOW")) return "NO_SHOW";
        return s;
    }
}
