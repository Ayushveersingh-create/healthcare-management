package com.sehatsetu.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * JDBC Data Access Object (DAO) for patient ratings and feedback reviews.
 */
@Repository
@SuppressWarnings("null")
public class FeedbackRepository {

    private final JdbcTemplate jdbcTemplate;

    public FeedbackRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> findAppointmentForPatient(Long appointmentId, Long patientId) {
        return jdbcTemplate.queryForList(
                "SELECT doctor_id FROM appointments WHERE id = ? AND patient_id = ?",
                appointmentId, patientId
        );
    }

    public boolean existsByAppointmentId(Long appointmentId) {
        List<Map<String, Object>> existing = jdbcTemplate.queryForList(
                "SELECT id FROM feedback WHERE appointment_id = ?",
                appointmentId
        );
        return !existing.isEmpty();
    }

    public void insertFeedback(Long appointmentId, Long patientId, Long doctorId, int rating, String comment) {
        jdbcTemplate.update(
                "INSERT INTO feedback (appointment_id, patient_id, doctor_id, rating, comment) VALUES (?, ?, ?, ?, ?)",
                appointmentId, patientId, doctorId, rating, comment
        );
    }

    public void recalculateDoctorRating(Long doctorId) {
        List<Map<String, Object>> stats = jdbcTemplate.queryForList(
                "SELECT AVG(rating) as avg_r, COUNT(*) as cnt FROM feedback WHERE doctor_id = ?",
                doctorId
        );
        if (!stats.isEmpty() && stats.get(0).get("avg_r") != null) {
            double avgR = ((Number) stats.get(0).get("avg_r")).doubleValue();
            int cnt = ((Number) stats.get(0).get("cnt")).intValue();
            jdbcTemplate.update(
                    "UPDATE doctor_profiles SET avg_rating = ?, total_reviews = ? WHERE id = ?",
                    avgR, cnt, doctorId
            );
        }
    }

    public List<Map<String, Object>> findByDoctorId(Long doctorId) {
        return jdbcTemplate.queryForList("""
            SELECT f.*, u.full_name as patient_name, a.reference_code as reference_id, a.appointment_date
            FROM feedback f
            JOIN users u ON f.patient_id = u.id
            LEFT JOIN appointments a ON f.appointment_id = a.id
            WHERE f.doctor_id = ?
            ORDER BY f.created_at DESC
        """, doctorId);
    }

    public List<Map<String, Object>> findAllReviews() {
        return jdbcTemplate.queryForList("""
            SELECT f.*, u.full_name as patient_name, a.reference_code as reference_id, a.appointment_date
            FROM feedback f
            JOIN users u ON f.patient_id = u.id
            LEFT JOIN appointments a ON f.appointment_id = a.id
            ORDER BY f.created_at DESC
        """);
    }
}
