package com.sehatsetu.service;

import com.sehatsetu.exception.BadRequestException;
import com.sehatsetu.exception.ForbiddenException;
import com.sehatsetu.repository.AdminRepository;
import com.sehatsetu.util.JwtUtil;
import com.sehatsetu.util.ValidationUtil;
import io.jsonwebtoken.Claims;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Business logic for platform administration: KPIs, analytics charts, moderation, settings, and audit logs.
 */
@Service
public class AdminService {

    private final AdminRepository adminRepository;

    public AdminService(AdminRepository adminRepository) {
        this.adminRepository = adminRepository;
    }

    private Claims requireAdmin(String authHeader) {
        Claims claims = JwtUtil.parseToken(authHeader);
        if (claims == null || !"ADMIN".equalsIgnoreCase((String) claims.get("role"))) {
            throw new ForbiddenException("Admin privileges required.");
        }
        return claims;
    }

    public Map<String, Object> getKPIs(String authHeader) {
        requireAdmin(authHeader);

        String todayStr = LocalDate.now(ValidationUtil.IST).toString();
        int totalUsers = adminRepository.countAllUsers();
        int totalDoctors = adminRepository.countAllDoctors();
        int totalPatients = adminRepository.countPatients();
        int totalAppointments = adminRepository.countAllAppointments();
        int todayAppointments = adminRepository.countAppointmentsByDate(todayStr);
        int completedAppointments = adminRepository.countCompletedAppointments();
        int cancelledAppointments = adminRepository.countCancelledAppointments();

        int successRate = totalAppointments > 0 ? (completedAppointments * 100 / totalAppointments) : 100;

        Map<String, Object> stats = Map.of(
                "total_users", totalUsers,
                "total_doctors", totalDoctors,
                "total_patients", totalPatients,
                "total_appointments", totalAppointments,
                "today_appointments", todayAppointments,
                "completed_appointments", completedAppointments,
                "cancelled_appointments", cancelledAppointments,
                "success_rate", successRate
        );

        Map<String, Object> response = new HashMap<>(stats);
        response.put("stats", stats);
        return response;
    }

    public Map<String, Object> getAnalytics(String authHeader) {
        requireAdmin(authHeader);

        List<Map<String, Object>> specialitiesData = adminRepository.findAppointmentsBySpeciality();
        List<Map<String, Object>> citiesData = adminRepository.findAppointmentsByCity();
        List<Map<String, Object>> rawModes = adminRepository.findAppointmentsByMode();

        List<Map<String, Object>> modesData = new ArrayList<>();
        for (Map<String, Object> r : rawModes) {
            String mode = (String) r.get("mode");
            String displayType = "VIDEO".equalsIgnoreCase(mode) ? "Video Consult" : "In-Clinic";
            modesData.add(Map.of("consultation_type", displayType, "category", displayType, "count", r.get("count")));
        }

        List<Map<String, Object>> rawTrends = adminRepository.findDailyTrends();
        List<Map<String, Object>> trendsData = new ArrayList<>();
        for (Map<String, Object> r : rawTrends) {
            Map<String, Object> m = new HashMap<>(r);
            m.put("category", r.get("appointment_date"));
            trendsData.add(m);
        }

        List<Map<String, Object>> topDoctors = adminRepository.findTopDoctors();

        return Map.of(
                "by_speciality", specialitiesData,
                "by_city", citiesData,
                "by_consultation_type", modesData,
                "trends", trendsData,
                "specialities", specialitiesData,
                "cities", citiesData,
                "modes", modesData,
                "daily_trends", trendsData,
                "top_doctors", topDoctors
        );
    }

    public Map<String, Object> getUsers(String authHeader, String search, String role, String status) {
        requireAdmin(authHeader);
        List<Map<String, Object>> users = adminRepository.findUsers(search, role, status);
        return Map.of("users", users, "count", users.size());
    }

    @Transactional
    public Map<String, Object> updateUserStatus(String authHeader, Long userId, Map<String, String> body) {
        Claims admin = requireAdmin(authHeader);
        String newStatus = body != null ? body.get("status") : null;
        if (newStatus == null || newStatus.isBlank()) {
            throw new BadRequestException("status is required.");
        }
        String normalized = newStatus.trim().toUpperCase();
        if (!List.of("ACTIVE", "SUSPENDED", "PENDING_VERIFICATION").contains(normalized)) {
            throw new BadRequestException("Invalid user status. Allowed: ACTIVE, SUSPENDED, PENDING_VERIFICATION.");
        }

        adminRepository.updateUserStatus(userId, normalized);
        adminRepository.insertAuditLog(
                admin.get("user_id", Long.class),
                "USER_STATUS_UPDATED",
                "Updated user #" + userId + " status to " + normalized,
                "127.0.0.1"
        );
        return Map.of("success", true, "message", "User status updated to " + normalized);
    }

    @Transactional
    public Map<String, Object> deleteUser(String authHeader, Long userId) {
        Claims admin = requireAdmin(authHeader);
        adminRepository.deleteUser(userId);
        adminRepository.insertAuditLog(
                admin.get("user_id", Long.class),
                "USER_DELETED",
                "Deleted user #" + userId,
                "127.0.0.1"
        );
        return Map.of("success", true, "message", "User deleted successfully.");
    }

    public Map<String, Object> getDoctors(String authHeader) {
        requireAdmin(authHeader);
        List<Map<String, Object>> doctors = adminRepository.findAllDoctors();
        return Map.of("doctors", doctors, "count", doctors.size());
    }

    @Transactional
    public Map<String, Object> updateDoctorVerification(String authHeader, Long doctorId, Map<String, String> body) {
        Claims admin = requireAdmin(authHeader);
        String status = body != null ? body.get("verification_status") : null;
        if (status == null || status.isBlank()) {
            throw new BadRequestException("verification_status is required.");
        }
        String normalized = status.trim().toUpperCase();
        if (!List.of("VERIFIED", "PENDING", "REJECTED").contains(normalized)) {
            throw new BadRequestException("Invalid verification_status. Allowed: VERIFIED, PENDING, REJECTED.");
        }

        adminRepository.updateDoctorVerification(doctorId, normalized);
        adminRepository.insertAuditLog(
                admin.get("user_id", Long.class),
                "DOCTOR_VERIFICATION_UPDATED",
                "Updated doctor #" + doctorId + " verification to " + normalized,
                "127.0.0.1"
        );
        return Map.of("success", true, "message", "Doctor verification status updated to " + normalized);
    }

    public Map<String, Object> getAllAppointments(String authHeader, String search, String status,
                                                  Long doctorId, Long patientId, String date) {
        requireAdmin(authHeader);

        String normalizedStatus = null;
        if (status != null && !status.trim().isEmpty() && !"ALL".equalsIgnoreCase(status)) {
            String norm = status.trim().toUpperCase();
            if (norm.contains("CONFIRM") || norm.contains("SCHEDULE")) normalizedStatus = "SCHEDULED";
            else if (norm.contains("COMPLETE")) normalizedStatus = "COMPLETED";
            else if (norm.contains("CANCEL")) normalizedStatus = "CANCELLED";
            else normalizedStatus = norm;
        }

        List<Map<String, Object>> rawList = adminRepository.findAppointmentsFiltered(search, normalizedStatus, doctorId, patientId, date);

        List<Map<String, Object>> formatted = new ArrayList<>();
        for (Map<String, Object> row : rawList) {
            Map<String, Object> map = new HashMap<>(row);
            String rawStatus = (String) map.get("status");
            String displayStatus = "SCHEDULED".equalsIgnoreCase(rawStatus) ? "Confirmed" :
                    ("COMPLETED".equalsIgnoreCase(rawStatus) ? "Completed" :
                    ("CANCELLED".equalsIgnoreCase(rawStatus) ? "Cancelled" : rawStatus));

            String mode = (String) map.get("mode");
            String consultType = "VIDEO".equalsIgnoreCase(mode) ? "Video Consult" : "In-Clinic";

            map.put("reference_id", map.get("reference_code"));
            map.put("consultation_type", consultType);
            map.put("status", displayStatus);
            map.put("appointment_date_formatted", ValidationUtil.formatDateIST((String) map.get("appointment_date")));
            map.put("appointment_time_12h", ValidationUtil.formatTime12h((String) map.get("appointment_time")));

            formatted.add(map);
        }

        return Map.of("appointments", formatted, "count", formatted.size());
    }

    public Map<String, Object> getSettings(String authHeader) {
        requireAdmin(authHeader);

        List<Map<String, Object>> list = adminRepository.findAllSettings();
        Map<String, String> settings = new HashMap<>();
        for (Map<String, Object> row : list) {
            settings.put((String) row.get("key"), (String) row.get("value"));
        }
        return Map.of("settings", settings);
    }

    @Transactional
    public Map<String, Object> updateSettings(String authHeader, Map<String, Object> body) {
        Claims admin = requireAdmin(authHeader);

        Object rawSettings = body != null ? body.get("settings") : null;
        if (rawSettings instanceof Map<?, ?> settingsMap) {
            for (Map.Entry<?, ?> entry : settingsMap.entrySet()) {
                adminRepository.upsertSetting(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
            }
            adminRepository.insertAuditLog(
                    admin.get("user_id", Long.class),
                    "SETTINGS_UPDATED",
                    "Updated system configuration settings",
                    "127.0.0.1"
            );
        }
        return Map.of("success", true, "message", "System settings updated successfully.");
    }

    public Map<String, Object> getAuditTrail(String authHeader, Integer limit) {
        requireAdmin(authHeader);
        int safeLimit = (limit != null && limit > 0 && limit <= 200) ? limit : 50;
        List<Map<String, Object>> logs = adminRepository.findAuditLogs(safeLimit);
        return Map.of("logs", logs, "activity_logs", logs);
    }
}
