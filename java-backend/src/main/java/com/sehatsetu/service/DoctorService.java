package com.sehatsetu.service;

import com.sehatsetu.exception.BadRequestException;
import com.sehatsetu.exception.ForbiddenException;
import com.sehatsetu.exception.ResourceNotFoundException;
import com.sehatsetu.exception.UnauthorizedException;
import com.sehatsetu.repository.AppointmentRepository;
import com.sehatsetu.repository.DoctorRepository;
import com.sehatsetu.repository.FeedbackRepository;
import com.sehatsetu.repository.MedicalRecordRepository;
import com.sehatsetu.repository.UserRepository;
import com.sehatsetu.util.JwtUtil;
import com.sehatsetu.util.ValidationUtil;
import io.jsonwebtoken.Claims;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Business logic for doctor discovery, dynamic slot generation, schedule management, and clinical patient views.
 */
@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;
    private final FeedbackRepository feedbackRepository;
    private final UserRepository userRepository;
    private final MedicalRecordRepository medicalRecordRepository;

    public DoctorService(DoctorRepository doctorRepository,
                         AppointmentRepository appointmentRepository,
                         FeedbackRepository feedbackRepository,
                         UserRepository userRepository,
                         MedicalRecordRepository medicalRecordRepository) {
        this.doctorRepository = doctorRepository;
        this.appointmentRepository = appointmentRepository;
        this.feedbackRepository = feedbackRepository;
        this.userRepository = userRepository;
        this.medicalRecordRepository = medicalRecordRepository;
    }

    public Map<String, Object> searchDoctors(String search, String q, Long specialityId,
                                             String speciality, String city, String sortBy) {
        String searchTerm = search != null ? search : q;
        List<Map<String, Object>> doctors = doctorRepository.searchVerifiedDoctors(searchTerm, specialityId, speciality, city, sortBy);

        List<Map<String, Object>> formattedDoctors = new ArrayList<>();
        for (Map<String, Object> doc : doctors) {
            Map<String, Object> map = new HashMap<>(doc);
            map.put("languages", "English, Hindi");
            map.put("consultation_modes", List.of("In-Clinic", "Video Consult"));
            formattedDoctors.add(map);
        }

        return Map.of("doctors", formattedDoctors, "count", formattedDoctors.size());
    }

    public Map<String, Object> getDoctorDetail(Long id) {
        List<Map<String, Object>> doctors = doctorRepository.findDoctorDetailById(id);
        if (doctors.isEmpty()) {
            throw new ResourceNotFoundException("Doctor profile not found.");
        }

        Map<String, Object> doctor = new HashMap<>(doctors.get(0));
        doctor.put("languages", "English, Hindi");
        doctor.put("consultation_modes", List.of("In-Clinic", "Video Consult"));

        List<Map<String, Object>> schedules = doctorRepository.findSchedulesByDoctorId(id);
        doctor.put("schedules", schedules);

        List<Map<String, Object>> reviews = feedbackRepository.findByDoctorId(id);
        doctor.put("reviews", reviews);

        return Map.of("doctor", doctor, "schedules", schedules, "doctor_id", id);
    }

    /**
     * Generates real-time 12h/24h availability slots for a doctor on a given date,
     * excluding break windows, already booked slots, blocked dates, and past times.
     */
    public Map<String, Object> getAvailableSlots(Long doctorId, String date) {
        LocalDate localDate = ValidationUtil.parseDate(date, "Invalid date format. Expected YYYY-MM-DD.");
        LocalDate todayIST = LocalDate.now(ValidationUtil.IST);
        LocalTime nowIST = LocalTime.now(ValidationUtil.IST);

        if (localDate.isBefore(todayIST)) {
            return Map.of(
                    "success", true,
                    "date", date,
                    "is_past", true,
                    "total_slots", 0,
                    "slots", List.of(),
                    "available_slots", List.of(),
                    "message", "Appointments cannot be scheduled for past dates."
            );
        }

        if (doctorRepository.isDateBlocked(doctorId, date)) {
            return Map.of(
                    "success", true,
                    "date", date,
                    "is_blocked", true,
                    "total_slots", 0,
                    "slots", List.of(),
                    "available_slots", List.of(),
                    "message", "Doctor is unavailable on this date (Blocked Date / Holiday)."
            );
        }

        int dayOfWeek = localDate.getDayOfWeek().getValue() % 7; // 0=Sun..6=Sat
        List<Map<String, Object>> schedule = doctorRepository.findAvailableScheduleForDay(doctorId, dayOfWeek);
        if (schedule.isEmpty()) {
            return Map.of(
                    "success", true,
                    "date", date,
                    "slots", List.of(),
                    "available_slots", List.of(),
                    "message", "Doctor is not available on this day of the week."
            );
        }

        Map<String, Object> sched = schedule.get(0);
        LocalTime startTime = LocalTime.parse((String) sched.get("start_time"));
        LocalTime endTime = LocalTime.parse((String) sched.get("end_time"));
        int durationMins = ((Number) sched.get("slot_duration_mins")).intValue();

        String rawBreakStart = (String) sched.get("break_start");
        String rawBreakEnd = (String) sched.get("break_end");
        LocalTime breakStart = (rawBreakStart != null && !rawBreakStart.isEmpty()) ? LocalTime.parse(rawBreakStart) : null;
        LocalTime breakEnd = (rawBreakEnd != null && !rawBreakEnd.isEmpty()) ? LocalTime.parse(rawBreakEnd) : null;

        Set<String> bookedSet = new HashSet<>(appointmentRepository.findBookedTimes(doctorId, date));

        List<Map<String, Object>> slots = new ArrayList<>();
        LocalTime current = startTime;

        while (!current.plusMinutes(durationMins).isAfter(endTime)) {
            LocalTime next = current.plusMinutes(durationMins);
            boolean isBreak = (breakStart != null && breakEnd != null)
                    && (current.isBefore(breakEnd) && next.isAfter(breakStart));

            String slotStr24 = current.format(ValidationUtil.TIME_24);
            String slotStr12 = current.format(ValidationUtil.TIME_12);

            boolean isAlreadyBooked = bookedSet.contains(slotStr24);
            boolean isPastTime = localDate.equals(todayIST) && current.isBefore(nowIST);
            boolean isAvailable = !isBreak && !isAlreadyBooked && !isPastTime;

            if (!isBreak) {
                Map<String, Object> slotObj = new HashMap<>();
                slotObj.put("time", slotStr24);
                slotObj.put("time_24", slotStr24);
                slotObj.put("time_12", slotStr12);
                slotObj.put("is_available", isAvailable);
                slotObj.put("available", isAvailable);
                slotObj.put("status", isAlreadyBooked ? "BOOKED" : (isPastTime ? "PASSED" : "AVAILABLE"));
                slotObj.put("reason", isAlreadyBooked ? "Already booked" : (isPastTime ? "Slot time passed" : "Available"));
                slots.add(slotObj);
            }
            current = next;
        }

        return Map.of(
                "success", true,
                "date", date,
                "total_slots", slots.size(),
                "slots", slots,
                "available_slots", slots
        );
    }

    public Map<String, Object> getDoctorDashboardStats(String authHeader) {
        Long docId = requireDoctorId(authHeader);
        String todayStr = LocalDate.now(ValidationUtil.IST).toString();

        int todayTotal = doctorRepository.countTodayAppointments(docId, todayStr);
        int totalUpcoming = doctorRepository.countUpcomingAppointments(docId, todayStr);
        int totalCompleted = doctorRepository.countCompletedAppointments(docId);
        int totalPatients = doctorRepository.countDistinctPatients(docId);

        List<Map<String, Object>> docMeta = doctorRepository.findRatingMeta(docId);
        List<Map<String, Object>> nextApts = doctorRepository.findNextAppointment(docId, todayStr);

        Map<String, Object> nextMap = null;
        if (!nextApts.isEmpty()) {
            Map<String, Object> rawNext = new HashMap<>(nextApts.get(0));
            String mode = (String) rawNext.get("mode");
            rawNext.put("consultation_type", "VIDEO".equalsIgnoreCase(mode) ? "Video Consult" : "In-Clinic");
            rawNext.put("status", "Confirmed");
            nextMap = rawNext;
        }

        Map<String, Object> res = new HashMap<>();
        res.put("today_total", todayTotal);
        res.put("upcoming_total", totalUpcoming);
        res.put("upcoming_appointments", totalUpcoming);
        res.put("completed_consultations", totalCompleted);
        res.put("completed_appointments", totalCompleted);
        res.put("patients_seen", totalPatients);
        res.put("total_patients_seen", totalPatients);
        res.put("avg_rating", !docMeta.isEmpty() ? docMeta.get(0).get("avg_rating") : 5.0);
        res.put("total_reviews", !docMeta.isEmpty() ? docMeta.get(0).get("total_reviews") : 0);
        res.put("next_appointment", nextMap);

        return res;
    }

    public Map<String, Object> getMySchedule(String authHeader) {
        Long docId = requireDoctorId(authHeader);
        List<Map<String, Object>> rawSchedules = doctorRepository.findAllScheduleColumnsByDoctorId(docId);
        List<Map<String, Object>> blockedDates = doctorRepository.findBlockedDatesByDoctorId(docId);

        List<Map<String, Object>> schedules = new ArrayList<>();
        for (Map<String, Object> s : rawSchedules) {
            Map<String, Object> m = new HashMap<>(s);
            m.put("is_active", s.get("is_available"));
            schedules.add(m);
        }

        return Map.of("schedules", schedules, "blocked_dates", blockedDates);
    }

    @Transactional
    public Map<String, Object> updateMySchedule(String authHeader, Map<String, Object> req) {
        Long docId = requireDoctorId(authHeader);
        Object rawList = req != null ? req.get("schedules") : null;

        if (rawList instanceof List<?> list) {
            for (Object obj : list) {
                if (obj instanceof Map<?, ?> item) {
                    int dayOfWeek = ((Number) item.get("day_of_week")).intValue();
                    String startTime = (String) item.get("start_time");
                    String endTime = (String) item.get("end_time");
                    String breakStart = (String) item.get("break_start");
                    String breakEnd = (String) item.get("break_end");
                    int duration = item.get("slot_duration_mins") != null
                            ? ((Number) item.get("slot_duration_mins")).intValue()
                            : 30;
                    int isAvailable = 1;
                    if (item.containsKey("is_active")) {
                        Object act = item.get("is_active");
                        isAvailable = (Boolean.TRUE.equals(act) || Integer.valueOf(1).equals(act)) ? 1 : 0;
                    } else if (item.containsKey("is_available")) {
                        Object avail = item.get("is_available");
                        isAvailable = (Boolean.TRUE.equals(avail) || Integer.valueOf(1).equals(avail)) ? 1 : 0;
                    }
                    doctorRepository.upsertSchedule(docId, dayOfWeek, startTime, endTime, duration, breakStart, breakEnd, isAvailable);
                }
            }
        }

        return Map.of("success", true, "message", "Schedule updated successfully.");
    }

    public Map<String, Object> getMyBlockedDates(String authHeader) {
        Long docId = requireDoctorId(authHeader);
        return Map.of("blocked_dates", doctorRepository.findBlockedDatesByDoctorId(docId));
    }

    public Map<String, Object> addBlockedDate(String authHeader, Map<String, Object> req) {
        Long docId = requireDoctorId(authHeader);
        String blockedDate = req != null ? (String) req.get("blocked_date") : null;
        if (blockedDate == null || blockedDate.isBlank()) {
            throw new BadRequestException("blocked_date is required.");
        }
        ValidationUtil.parseDate(blockedDate, "Invalid blocked_date format. Expected YYYY-MM-DD.");
        String reason = req.get("reason") != null ? (String) req.get("reason") : "Doctor Leave";

        doctorRepository.addBlockedDate(docId, blockedDate, reason);
        return Map.of("success", true, "message", "Blocked date added successfully.");
    }

    public Map<String, Object> deleteBlockedDate(String authHeader, Long blockedId) {
        Long docId = requireDoctorId(authHeader);
        doctorRepository.deleteBlockedDate(blockedId, docId);
        return Map.of("success", true, "message", "Blocked date removed successfully.");
    }

    public Map<String, Object> getMyPatients(String authHeader) {
        Long docId = requireDoctorId(authHeader);
        return Map.of("patients", doctorRepository.findPatientsByDoctorId(docId));
    }

    public Map<String, Object> getDoctorPatientDetail(String authHeader, Long patientId) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }

        Long authUserId = claims.get("user_id", Long.class);
        String role = (String) claims.get("role");

        if ("DOCTOR".equalsIgnoreCase(role)) {
            Long docId = doctorRepository.findDoctorIdByUserId(authUserId);
            if (docId == null || !doctorRepository.hasDoctorAppointmentWithPatient(docId, patientId)) {
                throw new ForbiddenException("Access denied. Doctor has no consultation records with this patient.");
            }
        } else if (!"ADMIN".equalsIgnoreCase(role)) {
            throw new ForbiddenException("Access denied. Only doctors and admins can view patient details.");
        }

        List<Map<String, Object>> users = userRepository.findPublicUserById(patientId);
        if (users.isEmpty()) {
            throw new ResourceNotFoundException("Patient account not found.");
        }

        List<Map<String, Object>> profiles = userRepository.findPatientProfileByUserId(patientId);
        Map<String, Object> profile = profiles.isEmpty() ? Map.of() : profiles.get(0);

        return Map.of(
                "success", true,
                "patient", new HashMap<>(users.get(0)),
                "profile", profile,
                "appointments", appointmentRepository.findPatientAppointmentsDetailedHistory(patientId),
                "records", medicalRecordRepository.findSummaryByPatientId(patientId)
        );
    }

    private Long requireDoctorId(String authHeader) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null) {
            throw new UnauthorizedException("Unauthorized");
        }
        Long userId = claims.get("user_id", Long.class);
        Long docId = doctorRepository.findDoctorIdByUserId(userId);
        if (docId == null) {
            throw new ResourceNotFoundException("Doctor profile not found.");
        }
        return docId;
    }
}
