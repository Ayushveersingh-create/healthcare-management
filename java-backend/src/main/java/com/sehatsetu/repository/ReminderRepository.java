package com.sehatsetu.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * JDBC Data Access Object (DAO) for the Appointment Reminder System.
 */
@Repository
@SuppressWarnings("null")
public class ReminderRepository {

    private final JdbcTemplate jdbcTemplate;

    public ReminderRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void upsertReminder(Long appointmentId, Long patientId, String reminderType, String channel,
                               String scheduledFor, String status, String patientConfirmation,
                               String message, boolean markSentNow) {
        jdbcTemplate.update("""
            INSERT INTO appointment_reminders
                (appointment_id, patient_id, reminder_type, channel, scheduled_for, sent_at, status, patient_confirmation, message, updated_at)
            VALUES (?, ?, ?, ?, ?, CASE WHEN ? = 1 THEN CURRENT_TIMESTAMP ELSE NULL END, ?, ?, ?, CURRENT_TIMESTAMP)
            ON CONFLICT(appointment_id) DO UPDATE SET
                reminder_type = excluded.reminder_type,
                channel = excluded.channel,
                scheduled_for = excluded.scheduled_for,
                sent_at = CASE WHEN ? = 1 THEN CURRENT_TIMESTAMP ELSE appointment_reminders.sent_at END,
                status = excluded.status,
                patient_confirmation = excluded.patient_confirmation,
                message = excluded.message,
                updated_at = CURRENT_TIMESTAMP
        """, appointmentId, patientId, reminderType, channel, scheduledFor,
             markSentNow ? 1 : 0, status, patientConfirmation, message, markSentNow ? 1 : 0);
    }

    public List<Map<String, Object>> findById(Long reminderId) {
        return jdbcTemplate.queryForList("SELECT * FROM appointment_reminders WHERE id = ?", reminderId);
    }

    public List<Map<String, Object>> findByAppointmentId(Long appointmentId) {
        return jdbcTemplate.queryForList("SELECT * FROM appointment_reminders WHERE appointment_id = ?", appointmentId);
    }

    public List<Map<String, Object>> findUpcomingRemindersForPatient(Long patientId, String todayStr) {
        return jdbcTemplate.queryForList("""
            SELECT ar.*, a.reference_code, a.appointment_date, a.appointment_time, a.mode, a.status as appointment_status,
                   a.reason_for_visit, a.doctor_id, u_doc.full_name as doctor_name, s.name as speciality_name,
                   c.name as clinic_name, c.city as clinic_city
            FROM appointment_reminders ar
            JOIN appointments a ON ar.appointment_id = a.id
            JOIN doctor_profiles dp ON a.doctor_id = dp.id
            JOIN users u_doc ON dp.user_id = u_doc.id
            JOIN specialities s ON dp.speciality_id = s.id
            JOIN clinics c ON a.clinic_id = c.id
            WHERE ar.patient_id = ?
              AND UPPER(a.status) = 'SCHEDULED'
              AND a.appointment_date >= ?
              AND ar.status != 'DISMISSED'
            ORDER BY a.appointment_date ASC, a.appointment_time ASC
        """, patientId, todayStr);
    }

    public List<Map<String, Object>> findUpcomingRemindersForDoctor(Long doctorId, String todayStr) {
        return jdbcTemplate.queryForList("""
            SELECT ar.*, a.reference_code, a.appointment_date, a.appointment_time, a.mode, a.status as appointment_status,
                   a.reason_for_visit, u_pat.full_name as patient_name, u_pat.mobile as patient_mobile,
                   c.name as clinic_name
            FROM appointment_reminders ar
            JOIN appointments a ON ar.appointment_id = a.id
            JOIN users u_pat ON a.patient_id = u_pat.id
            JOIN clinics c ON a.clinic_id = c.id
            WHERE a.doctor_id = ?
              AND UPPER(a.status) = 'SCHEDULED'
              AND a.appointment_date >= ?
            ORDER BY a.appointment_date ASC, a.appointment_time ASC
        """, doctorId, todayStr);
    }

    public List<Map<String, Object>> findAllUpcomingReminders(String todayStr) {
        return jdbcTemplate.queryForList("""
            SELECT ar.*, a.reference_code, a.appointment_date, a.appointment_time, a.mode, a.status as appointment_status,
                   a.reason_for_visit, u_pat.full_name as patient_name, u_doc.full_name as doctor_name,
                   s.name as speciality_name, c.name as clinic_name
            FROM appointment_reminders ar
            JOIN appointments a ON ar.appointment_id = a.id
            JOIN users u_pat ON a.patient_id = u_pat.id
            JOIN doctor_profiles dp ON a.doctor_id = dp.id
            JOIN users u_doc ON dp.user_id = u_doc.id
            JOIN specialities s ON dp.speciality_id = s.id
            JOIN clinics c ON a.clinic_id = c.id
            WHERE UPPER(a.status) = 'SCHEDULED'
              AND a.appointment_date >= ?
            ORDER BY a.appointment_date ASC, a.appointment_time ASC
        """, todayStr);
    }

    public List<Map<String, Object>> findDueAppointmentsWithoutSentReminder(String todayStr, String endDateStr) {
        return jdbcTemplate.queryForList("""
            SELECT a.id as appointment_id, a.patient_id, a.doctor_id, a.reference_code,
                   a.appointment_date, a.appointment_time, a.mode,
                   u_doc.full_name as doctor_name, u_pat.full_name as patient_name, c.name as clinic_name
            FROM appointments a
            JOIN doctor_profiles dp ON a.doctor_id = dp.id
            JOIN users u_doc ON dp.user_id = u_doc.id
            JOIN users u_pat ON a.patient_id = u_pat.id
            JOIN clinics c ON a.clinic_id = c.id
            LEFT JOIN appointment_reminders ar ON a.id = ar.appointment_id
            WHERE UPPER(a.status) = 'SCHEDULED'
              AND a.appointment_date >= ?
              AND a.appointment_date <= ?
              AND (ar.id IS NULL OR ar.status = 'PENDING')
        """, todayStr, endDateStr);
    }

    public void updateConfirmation(Long reminderId, String status, String patientConfirmation) {
        jdbcTemplate.update(
                "UPDATE appointment_reminders SET status = ?, patient_confirmation = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                status, patientConfirmation, reminderId
        );
    }

    public void dismissByAppointmentId(Long appointmentId) {
        jdbcTemplate.update(
                "UPDATE appointment_reminders SET status = 'DISMISSED', updated_at = CURRENT_TIMESTAMP WHERE appointment_id = ?",
                appointmentId
        );
    }
}
