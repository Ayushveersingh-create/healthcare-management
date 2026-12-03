package com.sehatsetu.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * JDBC Data Access Object (DAO) for appointment booking, slot collision checks, rescheduling, and status updates.
 */
@Repository
@SuppressWarnings("null")
public class AppointmentRepository {

    private final JdbcTemplate jdbcTemplate;

    public AppointmentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<String> findBookedTimes(Long doctorId, String date) {
        return jdbcTemplate.queryForList(
                "SELECT appointment_time FROM appointments WHERE doctor_id = ? AND appointment_date = ? AND status NOT IN ('CANCELLED', 'REJECTED', 'Cancelled', 'Rejected')",
                String.class, doctorId, date
        );
    }

    public boolean existsActiveCollision(Long doctorId, String date, String time, Long excludeAppointmentId) {
        if (excludeAppointmentId == null) {
            List<Map<String, Object>> existing = jdbcTemplate.queryForList(
                    "SELECT id FROM appointments WHERE doctor_id = ? AND appointment_date = ? AND appointment_time = ? AND status NOT IN ('CANCELLED', 'REJECTED', 'Cancelled', 'Rejected')",
                    doctorId, date, time
            );
            return !existing.isEmpty();
        }
        List<Map<String, Object>> collision = jdbcTemplate.queryForList(
                "SELECT id FROM appointments WHERE doctor_id = ? AND appointment_date = ? AND appointment_time = ? AND status NOT IN ('CANCELLED', 'REJECTED', 'Cancelled', 'Rejected') AND id != ?",
                doctorId, date, time, excludeAppointmentId
        );
        return !collision.isEmpty();
    }

    public Long insertAppointment(String refCode, Long patientId, Long doctorId, Long clinicId,
                                  String appointmentDate, String appointmentTime, String mode, String reason) {
        jdbcTemplate.update("""
            INSERT INTO appointments (reference_code, patient_id, doctor_id, clinic_id, appointment_date, appointment_time, mode, status, reason_for_visit)
            VALUES (?, ?, ?, ?, ?, ?, ?, 'SCHEDULED', ?)
        """, refCode, patientId, doctorId, clinicId, appointmentDate, appointmentTime, mode, reason);
        return jdbcTemplate.queryForObject("SELECT id FROM appointments WHERE reference_code = ?", Long.class, refCode);
    }

    public List<Map<String, Object>> findById(Long appointmentId) {
        return jdbcTemplate.queryForList("SELECT * FROM appointments WHERE id = ?", appointmentId);
    }

    public List<Map<String, Object>> findDetailedById(Long appointmentId) {
        return jdbcTemplate.queryForList("""
            SELECT a.*, u_pat.full_name as patient_name, u_doc.full_name as doctor_name, u_doc.id as doctor_user_id,
                   s.name as speciality_name, c.name as clinic_name, c.city as clinic_city
            FROM appointments a
            JOIN users u_pat ON a.patient_id = u_pat.id
            JOIN doctor_profiles dp ON a.doctor_id = dp.id
            JOIN users u_doc ON dp.user_id = u_doc.id
            JOIN specialities s ON dp.speciality_id = s.id
            JOIN clinics c ON a.clinic_id = c.id
            WHERE a.id = ?
        """, appointmentId);
    }

    public void updateScheduleSlot(Long appointmentId, String newDate, String newTime) {
        jdbcTemplate.update(
                "UPDATE appointments SET appointment_date = ?, appointment_time = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                newDate, newTime, appointmentId
        );
    }

    public void cancelAppointment(Long appointmentId, String reason) {
        jdbcTemplate.update(
                "UPDATE appointments SET status = 'CANCELLED', cancellation_reason = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                reason, appointmentId
        );
    }

    public void updateStatus(Long appointmentId, String normalizedStatus) {
        jdbcTemplate.update(
                "UPDATE appointments SET status = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                normalizedStatus, appointmentId
        );
    }

    public List<Map<String, Object>> findPatientAppointments(Long patientId) {
        return jdbcTemplate.queryForList("""
            SELECT a.*, u_doc.full_name as doctor_name, s.name as speciality_name, c.name as clinic_name, c.city as clinic_city,
                   mr.id as medical_record_id, fb.id as feedback_id, fb.rating as feedback_rating,
                   ar.id as reminder_id, ar.status as reminder_status, ar.patient_confirmation as reminder_confirmation, ar.sent_at as reminder_sent_at
            FROM appointments a
            JOIN doctor_profiles dp ON a.doctor_id = dp.id
            JOIN users u_doc ON dp.user_id = u_doc.id
            JOIN specialities s ON dp.speciality_id = s.id
            JOIN clinics c ON a.clinic_id = c.id
            LEFT JOIN medical_records mr ON a.id = mr.appointment_id
            LEFT JOIN feedback fb ON a.id = fb.appointment_id
            LEFT JOIN appointment_reminders ar ON a.id = ar.appointment_id
            WHERE a.patient_id = ?
            ORDER BY a.appointment_date DESC, a.appointment_time DESC
        """, patientId);
    }

    public List<Map<String, Object>> findDoctorAppointments(Long doctorId) {
        return jdbcTemplate.queryForList("""
            SELECT a.*, u_pat.full_name as patient_name, u_pat.mobile as patient_mobile, u_pat.gender as patient_gender, u_pat.city as patient_city, c.name as clinic_name,
                   mr.id as medical_record_id, fb.id as feedback_id, fb.rating as feedback_rating,
                   ar.id as reminder_id, ar.status as reminder_status, ar.patient_confirmation as reminder_confirmation, ar.sent_at as reminder_sent_at
            FROM appointments a
            JOIN users u_pat ON a.patient_id = u_pat.id
            JOIN clinics c ON a.clinic_id = c.id
            LEFT JOIN medical_records mr ON a.id = mr.appointment_id
            LEFT JOIN feedback fb ON a.id = fb.appointment_id
            LEFT JOIN appointment_reminders ar ON a.id = ar.appointment_id
            WHERE a.doctor_id = ?
            ORDER BY a.appointment_date DESC, a.appointment_time DESC
        """, doctorId);
    }

    public List<Map<String, Object>> findPatientAppointmentsDetailedHistory(Long patientId) {
        return jdbcTemplate.queryForList("""
            SELECT a.*, u_doc.full_name as doctor_name, s.name as speciality_name, c.name as clinic_name
            FROM appointments a
            JOIN doctor_profiles dp ON a.doctor_id = dp.id
            JOIN users u_doc ON dp.user_id = u_doc.id
            JOIN specialities s ON dp.speciality_id = s.id
            JOIN clinics c ON a.clinic_id = c.id
            WHERE a.patient_id = ?
            ORDER BY a.appointment_date DESC, a.appointment_time DESC
        """, patientId);
    }
}
