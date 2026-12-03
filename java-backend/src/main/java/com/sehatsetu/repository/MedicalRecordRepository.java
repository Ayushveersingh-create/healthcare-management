package com.sehatsetu.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * JDBC Data Access Object (DAO) for medical consultation records and prescriptions.
 */
@Repository
@SuppressWarnings("null")
public class MedicalRecordRepository {

    private final JdbcTemplate jdbcTemplate;

    public MedicalRecordRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Long insertRecord(Long appointmentId, Long patientId, Long doctorId, String diagnosisTitle,
                             String clinicalNotes, String prescriptions, String recordType, String followUpDate) {
        jdbcTemplate.update("""
            INSERT INTO medical_records (appointment_id, patient_id, doctor_id, diagnosis_title, clinical_notes, prescriptions, record_type, follow_up_date)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        """, appointmentId, patientId, doctorId, diagnosisTitle, clinicalNotes, prescriptions, recordType, followUpDate);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM medical_records WHERE appointment_id = ? ORDER BY id DESC LIMIT 1",
                Long.class, appointmentId
        );
    }

    public List<Map<String, Object>> findByPatientId(Long patientId) {
        return jdbcTemplate.queryForList("""
            SELECT mr.*, u_doc.full_name as doctor_name, s.name as speciality_name, c.name as clinic_name, a.appointment_date, a.reference_code
            FROM medical_records mr
            JOIN doctor_profiles dp ON mr.doctor_id = dp.id
            JOIN users u_doc ON dp.user_id = u_doc.id
            JOIN specialities s ON dp.speciality_id = s.id
            JOIN appointments a ON mr.appointment_id = a.id
            JOIN clinics c ON a.clinic_id = c.id
            WHERE mr.patient_id = ?
            ORDER BY mr.created_at DESC
        """, patientId);
    }

    public List<Map<String, Object>> findSummaryByPatientId(Long patientId) {
        return jdbcTemplate.queryForList("""
            SELECT mr.*, u_doc.full_name as doctor_name, s.name as speciality_name
            FROM medical_records mr
            JOIN doctor_profiles dp ON mr.doctor_id = dp.id
            JOIN users u_doc ON dp.user_id = u_doc.id
            JOIN specialities s ON dp.speciality_id = s.id
            WHERE mr.patient_id = ?
            ORDER BY mr.created_at DESC
        """, patientId);
    }

    public List<Map<String, Object>> findDetailedById(Long recordId) {
        return jdbcTemplate.queryForList("""
            SELECT mr.*, u_doc.full_name as doctor_name, s.name as speciality_name, c.name as clinic_name, a.appointment_date, a.reference_code,
                   u_pat.full_name as patient_name, u_pat.gender as patient_gender, u_pat.blood_group as patient_blood_group
            FROM medical_records mr
            JOIN doctor_profiles dp ON mr.doctor_id = dp.id
            JOIN users u_doc ON dp.user_id = u_doc.id
            JOIN users u_pat ON mr.patient_id = u_pat.id
            JOIN specialities s ON dp.speciality_id = s.id
            JOIN appointments a ON mr.appointment_id = a.id
            JOIN clinics c ON a.clinic_id = c.id
            WHERE mr.id = ?
        """, recordId);
    }
}
