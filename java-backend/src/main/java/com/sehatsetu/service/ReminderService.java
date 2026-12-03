package com.sehatsetu.service;

import com.sehatsetu.exception.BadRequestException;
import com.sehatsetu.exception.ForbiddenException;
import com.sehatsetu.exception.ResourceNotFoundException;
import com.sehatsetu.exception.UnauthorizedException;
import com.sehatsetu.repository.AdminRepository;
import com.sehatsetu.repository.AppointmentRepository;
import com.sehatsetu.repository.DoctorRepository;
import com.sehatsetu.repository.NotificationRepository;
import com.sehatsetu.repository.ReminderRepository;
import com.sehatsetu.util.JwtUtil;
import com.sehatsetu.util.ValidationUtil;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Business logic and automated scheduler for the Appointment Reminder System.
 * Creates, dispatches, and tracks patient confirmation of upcoming appointments.
 */
@Service
public class ReminderService {

    private final ReminderRepository reminderRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final NotificationRepository notificationRepository;
    private final AdminRepository adminRepository;

    @Value("${sehatsetu.reminders.lookahead-hours:48}")
    private int lookaheadHours;

    public ReminderService(ReminderRepository reminderRepository,
                           AppointmentRepository appointmentRepository,
                           DoctorRepository doctorRepository,
                           NotificationRepository notificationRepository,
                           AdminRepository adminRepository) {
        this.reminderRepository = reminderRepository;
        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.notificationRepository = notificationRepository;
        this.adminRepository = adminRepository;
    }

    /**
     * Automatically schedules or updates a reminder whenever an appointment is booked or rescheduled.
     */
    @Transactional
    public void scheduleOrRefreshReminderForAppointment(Long appointmentId) {
        List<Map<String, Object>> details = appointmentRepository.findDetailedById(appointmentId);
        if (details.isEmpty()) {
            return;
        }
        Map<String, Object> apt = details.get(0);
        Long patientId = ((Number) apt.get("patient_id")).longValue();
        String date = (String) apt.get("appointment_date");
        String time = (String) apt.get("appointment_time");
        String doctorName = (String) apt.get("doctor_name");
        String clinicName = (String) apt.get("clinic_name");
        String refCode = (String) apt.get("reference_code");

        LocalDate aptDate = LocalDate.parse(date);
        LocalDate today = LocalDate.now(ValidationUtil.IST);
        long daysUntil = ChronoUnit.DAYS.between(today, aptDate);
        boolean markSentImmediately = daysUntil <= 2 && daysUntil >= 0;

        String msg = String.format(
                "Reminder: Appointment (%s) with %s on %s at %s at %s.",
                refCode, doctorName, ValidationUtil.formatDateIST(date), ValidationUtil.formatTime12h(time), clinicName
        );

        reminderRepository.upsertReminder(
                appointmentId,
                patientId,
                "24H_BEFORE",
                "IN_APP",
                date + " " + time,
                markSentImmediately ? "SENT" : "PENDING",
                "UNCONFIRMED",
                msg,
                markSentImmediately
        );
    }

    public void dismissReminderForAppointment(Long appointmentId) {
        reminderRepository.dismissByAppointmentId(appointmentId);
    }

    /**
     * Returns upcoming reminders scoped by caller role (PATIENT -> own reminders, DOCTOR -> their patients, ADMIN -> all).
     */
    public Map<String, Object> getUpcomingReminders(String authHeader) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }

        Long userId = claims.get("user_id", Long.class);
        String role = (String) claims.get("role");
        String todayStr = LocalDate.now(ValidationUtil.IST).toString();

        List<Map<String, Object>> raw;
        if ("PATIENT".equalsIgnoreCase(role)) {
            raw = reminderRepository.findUpcomingRemindersForPatient(userId, todayStr);
        } else if ("DOCTOR".equalsIgnoreCase(role)) {
            Long docId = doctorRepository.findDoctorIdByUserId(userId);
            if (docId == null) {
                raw = List.of();
            } else {
                raw = reminderRepository.findUpcomingRemindersForDoctor(docId, todayStr);
            }
        } else if ("ADMIN".equalsIgnoreCase(role)) {
            raw = reminderRepository.findAllUpcomingReminders(todayStr);
        } else {
            raw = List.of();
        }

        List<Map<String, Object>> formatted = new ArrayList<>();
        LocalDate today = LocalDate.now(ValidationUtil.IST);
        for (Map<String, Object> r : raw) {
            Map<String, Object> m = new HashMap<>(r);
            String aptDate = (String) r.get("appointment_date");
            String aptTime = (String) r.get("appointment_time");
            m.put("appointment_date_formatted", ValidationUtil.formatDateIST(aptDate));
            m.put("appointment_time_12h", ValidationUtil.formatTime12h(aptTime));
            m.put("consultation_type", "VIDEO".equalsIgnoreCase((String) r.get("mode")) ? "Video Consult" : "In-Clinic");
            if (aptDate != null) {
                long daysAway = ChronoUnit.DAYS.between(today, LocalDate.parse(aptDate));
                m.put("days_until", daysAway);
                m.put("due_label", daysAway == 0 ? "Today" : (daysAway == 1 ? "Tomorrow" : "In " + daysAway + " days"));
            }
            formatted.add(m);
        }

        long pendingCount = formatted.stream().filter(r -> "PENDING".equalsIgnoreCase((String) r.get("status"))).count();
        long sentCount = formatted.stream().filter(r -> "SENT".equalsIgnoreCase((String) r.get("status"))).count();
        long confirmedCount = formatted.stream().filter(r -> "CONFIRMED".equalsIgnoreCase((String) r.get("patient_confirmation"))).count();

        return Map.of(
                "success", true,
                "reminders", formatted,
                "count", formatted.size(),
                "summary", Map.of(
                        "total", formatted.size(),
                        "pending", pendingCount,
                        "sent", sentCount,
                        "confirmed", confirmedCount
                )
        );
    }

    /**
     * Allows a Doctor (for their own appointment) or Admin to manually trigger/send a reminder notification
     * to the patient for an upcoming scheduled appointment.
     */
    @Transactional
    public Map<String, Object> sendManualReminder(String authHeader, Long appointmentId) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }

        String role = (String) claims.get("role");
        Long callerUserId = claims.get("user_id", Long.class);
        if (!"DOCTOR".equalsIgnoreCase(role) && !"ADMIN".equalsIgnoreCase(role)) {
            throw new ForbiddenException("Only doctors and admins can send appointment reminders.");
        }

        List<Map<String, Object>> details = appointmentRepository.findDetailedById(appointmentId);
        if (details.isEmpty()) {
            throw new ResourceNotFoundException("Appointment not found.");
        }

        Map<String, Object> apt = details.get(0);
        if ("DOCTOR".equalsIgnoreCase(role)) {
            Long myDocId = doctorRepository.findDoctorIdByUserId(callerUserId);
            Long aptDocId = ((Number) apt.get("doctor_id")).longValue();
            if (myDocId == null || !myDocId.equals(aptDocId)) {
                throw new ForbiddenException("You can only send reminders for your own appointments.");
            }
        }

        String status = (String) apt.get("status");
        if (!"SCHEDULED".equalsIgnoreCase(status)) {
            throw new BadRequestException("Reminders can only be sent for scheduled upcoming appointments.");
        }

        Long patientId = ((Number) apt.get("patient_id")).longValue();
        String doctorName = (String) apt.get("doctor_name");
        String clinicName = (String) apt.get("clinic_name");
        String refCode = (String) apt.get("reference_code");
        String date = (String) apt.get("appointment_date");
        String time = (String) apt.get("appointment_time");
        String dateFmt = ValidationUtil.formatDateIST(date);
        String time12 = ValidationUtil.formatTime12h(time);

        String message = String.format(
                "Upcoming Appointment Reminder: Your visit (%s) with %s is on %s at %s (%s). Please confirm your attendance.",
                refCode, doctorName, dateFmt, time12, clinicName
        );

        // Preserve existing confirmation if already confirmed, otherwise mark UNCONFIRMED + SENT
        List<Map<String, Object>> existing = reminderRepository.findByAppointmentId(appointmentId);
        String confirmation = (!existing.isEmpty() && "CONFIRMED".equalsIgnoreCase((String) existing.get(0).get("patient_confirmation")))
                ? "CONFIRMED"
                : "UNCONFIRMED";
        String remStatus = "CONFIRMED".equals(confirmation) ? "CONFIRMED" : "SENT";

        reminderRepository.upsertReminder(
                appointmentId, patientId, "MANUAL", "IN_APP", date + " " + time,
                remStatus, confirmation, message, true
        );

        notificationRepository.createNotification(
                patientId,
                "Appointment Reminder: " + dateFmt + " at " + time12,
                message,
                "REMINDER",
                "/patient/dashboard"
        );

        adminRepository.insertAuditLog(
                callerUserId,
                "REMINDER_SENT",
                "Sent appointment reminder for " + refCode + " (" + dateFmt + " " + time12 + ")",
                "127.0.0.1"
        );

        return Map.of(
                "success", true,
                "message", "Appointment reminder sent to patient for " + dateFmt + " at " + time12 + ".",
                "appointment_id", appointmentId,
                "reminder_status", remStatus
        );
    }

    /**
     * Dispatches reminders for all scheduled appointments occurring within the configured lookahead window.
     */
    @Scheduled(fixedDelayString = "${sehatsetu.reminders.poll-ms:300000}")
    @Transactional
    public int dispatchDueRemindersScheduled() {
        return dispatchDueRemindersInternal(null);
    }

    @Transactional
    public Map<String, Object> dispatchDueReminders(String authHeader) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }
        String role = (String) claims.get("role");
        if (!"ADMIN".equalsIgnoreCase(role) && !"DOCTOR".equalsIgnoreCase(role)) {
            throw new ForbiddenException("Only admins or doctors can trigger batch reminder dispatch.");
        }
        Long callerId = claims.get("user_id", Long.class);
        int dispatched = dispatchDueRemindersInternal(callerId);
        return Map.of(
                "success", true,
                "dispatched_count", dispatched,
                "message", dispatched > 0
                        ? "Dispatched " + dispatched + " upcoming appointment reminder(s)."
                        : "All upcoming appointments within " + lookaheadHours + "h already have active reminders."
        );
    }

    private int dispatchDueRemindersInternal(Long callerUserId) {
        LocalDate today = LocalDate.now(ValidationUtil.IST);
        int daysAhead = Math.max(1, (int) Math.ceil(lookaheadHours / 24.0));
        LocalDate endDate = today.plusDays(daysAhead);

        List<Map<String, Object>> due = reminderRepository.findDueAppointmentsWithoutSentReminder(today.toString(), endDate.toString());
        int count = 0;

        for (Map<String, Object> apt : due) {
            Long appointmentId = ((Number) apt.get("appointment_id")).longValue();
            Long patientId = ((Number) apt.get("patient_id")).longValue();
            String refCode = (String) apt.get("reference_code");
            String doctorName = (String) apt.get("doctor_name");
            String clinicName = (String) apt.get("clinic_name");
            String date = (String) apt.get("appointment_date");
            String time = (String) apt.get("appointment_time");
            String dateFmt = ValidationUtil.formatDateIST(date);
            String time12 = ValidationUtil.formatTime12h(time);

            String msg = String.format(
                    "Upcoming Appointment Reminder: Your visit (%s) with %s is scheduled for %s at %s (%s).",
                    refCode, doctorName, dateFmt, time12, clinicName
            );

            reminderRepository.upsertReminder(
                    appointmentId, patientId, "24H_BEFORE", "IN_APP", date + " " + time,
                    "SENT", "UNCONFIRMED", msg, true
            );

            notificationRepository.createNotification(
                    patientId,
                    "Upcoming Appointment: " + dateFmt + " at " + time12,
                    msg,
                    "REMINDER",
                    "/patient/dashboard"
            );
            count++;
        }

        if (count > 0 && callerUserId != null) {
            adminRepository.insertAuditLog(
                    callerUserId,
                    "REMINDER_BATCH_DISPATCH",
                    "Dispatched " + count + " upcoming appointment reminder(s)",
                    "127.0.0.1"
            );
        }
        return count;
    }

    /**
     * Allows a patient to confirm attendance from a reminder, updating confirmation status and notifying the doctor.
     */
    @Transactional
    public Map<String, Object> confirmReminder(String authHeader, Long reminderId) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }
        Long userId = claims.get("user_id", Long.class);
        String role = (String) claims.get("role");

        List<Map<String, Object>> reminders = reminderRepository.findById(reminderId);
        if (reminders.isEmpty()) {
            throw new ResourceNotFoundException("Reminder not found.");
        }

        Map<String, Object> reminder = reminders.get(0);
        Long patientId = ((Number) reminder.get("patient_id")).longValue();
        if (!"ADMIN".equalsIgnoreCase(role) && !userId.equals(patientId)) {
            throw new ForbiddenException("You can only confirm your own appointment reminders.");
        }

        reminderRepository.updateConfirmation(reminderId, "CONFIRMED", "CONFIRMED");

        Long appointmentId = ((Number) reminder.get("appointment_id")).longValue();
        List<Map<String, Object>> aptDetails = appointmentRepository.findDetailedById(appointmentId);
        if (!aptDetails.isEmpty()) {
            Map<String, Object> apt = aptDetails.get(0);
            Long doctorUserId = ((Number) apt.get("doctor_user_id")).longValue();
            String patientName = (String) apt.get("patient_name");
            String refCode = (String) apt.get("reference_code");
            String dateFmt = ValidationUtil.formatDateIST((String) apt.get("appointment_date"));
            String time12 = ValidationUtil.formatTime12h((String) apt.get("appointment_time"));

            notificationRepository.createNotification(
                    doctorUserId,
                    "Patient Confirmed Attendance",
                    patientName + " confirmed attendance for appointment " + refCode + " on " + dateFmt + " at " + time12 + ".",
                    "APPOINTMENT",
                    "/doctor/appointments"
            );
        }

        return Map.of(
                "success", true,
                "message", "Thank you! Your appointment attendance has been confirmed.",
                "status", "CONFIRMED",
                "patient_confirmation", "CONFIRMED"
        );
    }

    @Transactional
    public Map<String, Object> dismissReminder(String authHeader, Long reminderId) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }
        Long userId = claims.get("user_id", Long.class);
        String role = (String) claims.get("role");

        List<Map<String, Object>> reminders = reminderRepository.findById(reminderId);
        if (reminders.isEmpty()) {
            throw new ResourceNotFoundException("Reminder not found.");
        }

        Long patientId = ((Number) reminders.get(0).get("patient_id")).longValue();
        if (!"ADMIN".equalsIgnoreCase(role) && !userId.equals(patientId)) {
            throw new ForbiddenException("You can only dismiss your own appointment reminders.");
        }

        reminderRepository.updateConfirmation(reminderId, "DISMISSED", (String) reminders.get(0).get("patient_confirmation"));
        return Map.of("success", true, "message", "Reminder dismissed.");
    }
}
