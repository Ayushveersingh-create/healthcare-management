package com.sehatsetu.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * JDBC Data Access Object (DAO) for admin KPIs, analytics, moderation, settings, and audit logs.
 */
@Repository
@SuppressWarnings("null")
public class AdminRepository {

    private final JdbcTemplate jdbcTemplate;

    public AdminRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public int countAllUsers() {
        Integer v = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        return v != null ? v : 0;
    }

    public int countAllDoctors() {
        Integer v = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doctor_profiles", Integer.class);
        return v != null ? v : 0;
    }

    public int countPatients() {
        Integer v = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE role = 'PATIENT'", Integer.class);
        return v != null ? v : 0;
    }

    public int countAllAppointments() {
        Integer v = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM appointments", Integer.class);
        return v != null ? v : 0;
    }

    public int countAppointmentsByDate(String date) {
        Integer v = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM appointments WHERE appointment_date = ?", Integer.class, date);
        return v != null ? v : 0;
    }

    public int countCompletedAppointments() {
        Integer v = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM appointments WHERE status = 'COMPLETED'", Integer.class);
        return v != null ? v : 0;
    }

    public int countCancelledAppointments() {
        Integer v = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM appointments WHERE status IN ('CANCELLED', 'Cancelled')", Integer.class);
        return v != null ? v : 0;
    }

    public List<Map<String, Object>> findAppointmentsBySpeciality() {
        return jdbcTemplate.queryForList("""
            SELECT s.name as speciality, s.name as category, COUNT(a.id) as count
            FROM appointments a
            JOIN doctor_profiles dp ON a.doctor_id = dp.id
            JOIN specialities s ON dp.speciality_id = s.id
            GROUP BY s.name
            ORDER BY count DESC
        """);
    }

    public List<Map<String, Object>> findAppointmentsByCity() {
        return jdbcTemplate.queryForList("""
            SELECT c.city as city, c.city as category, COUNT(a.id) as count
            FROM appointments a
            JOIN clinics c ON a.clinic_id = c.id
            GROUP BY c.city
            ORDER BY count DESC
        """);
    }

    public List<Map<String, Object>> findAppointmentsByMode() {
        return jdbcTemplate.queryForList("""
            SELECT mode, COUNT(*) as count
            FROM appointments
            GROUP BY mode
        """);
    }

    public List<Map<String, Object>> findDailyTrends() {
        return jdbcTemplate.queryForList("""
            SELECT appointment_date,
                   COUNT(*) as total,
                   SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END) as completed,
                   SUM(CASE WHEN status IN ('CANCELLED', 'Cancelled') THEN 1 ELSE 0 END) as cancelled
            FROM appointments
            GROUP BY appointment_date
            ORDER BY appointment_date ASC
            LIMIT 14
        """);
    }

    public List<Map<String, Object>> findTopDoctors() {
        return jdbcTemplate.queryForList("""
            SELECT dp.id, u.full_name, s.name as speciality, c.city, dp.avg_rating as rating, COUNT(a.id) as appointment_count
            FROM doctor_profiles dp
            JOIN users u ON dp.user_id = u.id
            JOIN specialities s ON dp.speciality_id = s.id
            JOIN clinics c ON dp.clinic_id = c.id
            LEFT JOIN appointments a ON dp.id = a.doctor_id
            GROUP BY dp.id
            ORDER BY appointment_count DESC, rating DESC
            LIMIT 5
        """);
    }

    public List<Map<String, Object>> findUsers(String search, String role, String status) {
        StringBuilder sql = new StringBuilder("""
            SELECT u.id, u.email, u.role, u.full_name, u.mobile, u.city, u.status, u.created_at,
                   (SELECT COUNT(*) FROM appointments a WHERE a.patient_id = u.id) as appointment_count
            FROM users u
            WHERE 1=1
        """);
        List<Object> params = new ArrayList<>();

        if (search != null && !search.trim().isEmpty()) {
            sql.append(" AND (LOWER(u.full_name) LIKE ? OR LOWER(u.email) LIKE ? OR LOWER(u.city) LIKE ?)");
            String term = "%" + search.trim().toLowerCase() + "%";
            params.add(term);
            params.add(term);
            params.add(term);
        }
        if (role != null && !role.trim().isEmpty() && !"ALL".equalsIgnoreCase(role)) {
            sql.append(" AND UPPER(u.role) = ?");
            params.add(role.trim().toUpperCase());
        }
        if (status != null && !status.trim().isEmpty() && !"ALL".equalsIgnoreCase(status)) {
            sql.append(" AND UPPER(u.status) = ?");
            params.add(status.trim().toUpperCase());
        }

        sql.append(" ORDER BY u.created_at DESC");
        return jdbcTemplate.queryForList(sql.toString(), params.toArray());
    }

    public int updateUserStatus(Long userId, String status) {
        return jdbcTemplate.update(
                "UPDATE users SET status = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                status, userId
        );
    }

    public int deleteUser(Long userId) {
        return jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
    }

    public List<Map<String, Object>> findAllDoctors() {
        return jdbcTemplate.queryForList("""
            SELECT dp.id, dp.id as doctor_id, u.full_name, u.email, u.mobile, u.city, s.name as speciality, c.name as hospital_clinic, c.city as clinic_city,
                   dp.experience_years, dp.consultation_fee, dp.verification_status, dp.avg_rating as rating, dp.total_reviews as review_count
            FROM doctor_profiles dp
            JOIN users u ON dp.user_id = u.id
            JOIN specialities s ON dp.speciality_id = s.id
            JOIN clinics c ON dp.clinic_id = c.id
            ORDER BY dp.id DESC
        """);
    }

    public int updateDoctorVerification(Long doctorId, String verificationStatus) {
        return jdbcTemplate.update(
                "UPDATE doctor_profiles SET verification_status = ? WHERE id = ?",
                verificationStatus, doctorId
        );
    }

    public List<Map<String, Object>> findAppointmentsFiltered(String search, String normalizedStatus,
                                                              Long doctorId, Long patientId, String date) {
        StringBuilder sql = new StringBuilder("""
            SELECT a.*, u_pat.full_name as patient_name, u_doc.full_name as doctor_name, s.name as speciality, c.name as clinic_name,
                   ar.id as reminder_id, ar.status as reminder_status, ar.patient_confirmation as reminder_confirmation, ar.sent_at as reminder_sent_at
            FROM appointments a
            JOIN users u_pat ON a.patient_id = u_pat.id
            JOIN doctor_profiles dp ON a.doctor_id = dp.id
            JOIN users u_doc ON dp.user_id = u_doc.id
            JOIN specialities s ON dp.speciality_id = s.id
            JOIN clinics c ON a.clinic_id = c.id
            LEFT JOIN appointment_reminders ar ON a.id = ar.appointment_id
            WHERE 1=1
        """);
        List<Object> params = new ArrayList<>();

        if (search != null && !search.trim().isEmpty()) {
            sql.append(" AND (LOWER(u_pat.full_name) LIKE ? OR LOWER(u_doc.full_name) LIKE ? OR LOWER(a.reference_code) LIKE ? OR LOWER(s.name) LIKE ?)");
            String term = "%" + search.trim().toLowerCase() + "%";
            params.add(term);
            params.add(term);
            params.add(term);
            params.add(term);
        }

        if (normalizedStatus != null && !normalizedStatus.isBlank()) {
            sql.append(" AND UPPER(a.status) = ?");
            params.add(normalizedStatus);
        }

        if (doctorId != null && doctorId > 0) {
            sql.append(" AND a.doctor_id = ?");
            params.add(doctorId);
        }

        if (patientId != null && patientId > 0) {
            sql.append(" AND a.patient_id = ?");
            params.add(patientId);
        }

        if (date != null && !date.trim().isEmpty()) {
            sql.append(" AND a.appointment_date = ?");
            params.add(date.trim());
        }

        sql.append(" ORDER BY a.appointment_date DESC, a.appointment_time DESC");
        return jdbcTemplate.queryForList(sql.toString(), params.toArray());
    }

    public List<Map<String, Object>> findAllSettings() {
        return jdbcTemplate.queryForList("SELECT key, value FROM system_settings");
    }

    public void upsertSetting(String key, String value) {
        jdbcTemplate.update(
                "INSERT INTO system_settings (key, value, updated_at) VALUES (?, ?, CURRENT_TIMESTAMP) ON CONFLICT(key) DO UPDATE SET value = excluded.value, updated_at = CURRENT_TIMESTAMP",
                key, value
        );
    }

    public List<Map<String, Object>> findAuditLogs(int limit) {
        return jdbcTemplate.queryForList("""
            SELECT al.*, u.full_name as user_name, u.role as user_role
            FROM audit_logs al
            LEFT JOIN users u ON al.user_id = u.id
            ORDER BY al.created_at DESC
            LIMIT ?
        """, limit);
    }

    public void insertAuditLog(Long userId, String action, String details, String ipAddress) {
        jdbcTemplate.update(
                "INSERT INTO audit_logs (user_id, action, details, ip_address) VALUES (?, ?, ?, ?)",
                userId, action, details, ipAddress
        );
    }
}
