package com.sehatsetu.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * JDBC Data Access Object (DAO) for users, patient profiles, and authentication queries.
 */
@Repository
@SuppressWarnings("null")
public class UserRepository {

    private final JdbcTemplate jdbcTemplate;

    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> findAuthUserByEmail(String email) {
        return jdbcTemplate.queryForList(
                "SELECT id, email, password_hash, role, full_name, mobile, city, status FROM users WHERE LOWER(email) = LOWER(?)",
                email
        );
    }

    public boolean existsByEmail(String email) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE LOWER(email) = LOWER(?)",
                Integer.class,
                email
        );
        return count != null && count > 0;
    }

    public Long insertPatientUser(String email, String pwHash, String fullName, String mobile, String city,
                                  String dob, String gender, String bloodGroup, String address, String emergencyContact) {
        jdbcTemplate.update("""
            INSERT INTO users (email, password_hash, role, full_name, mobile, city, dob, gender, blood_group, address, emergency_contact, status)
            VALUES (?, ?, 'PATIENT', ?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE')
        """, email, pwHash, fullName, mobile, city, dob, gender, bloodGroup, address, emergencyContact);
        return jdbcTemplate.queryForObject("SELECT last_insert_rowid()", Long.class);
    }

    public void insertInitialPatientProfile(Long userId, String bloodGroup, String emergencyPhone) {
        jdbcTemplate.update(
                "INSERT INTO patient_profiles (user_id, blood_group, emergency_phone) VALUES (?, ?, ?)",
                userId, bloodGroup, emergencyPhone
        );
    }

    public List<Map<String, Object>> findPublicUserById(Long userId) {
        return jdbcTemplate.queryForList(
                "SELECT id, email, role, full_name, mobile, city, dob, gender, blood_group, address, emergency_contact, status FROM users WHERE id = ?",
                userId
        );
    }

    public List<Map<String, Object>> findPatientProfileByUserId(Long userId) {
        return jdbcTemplate.queryForList("SELECT * FROM patient_profiles WHERE user_id = ?", userId);
    }

    public List<Map<String, Object>> findDoctorProfileDetailsByUserId(Long userId) {
        return jdbcTemplate.queryForList("""
            SELECT dp.*, s.name as speciality_name, c.name as clinic_name, c.city as clinic_city
            FROM doctor_profiles dp
            JOIN specialities s ON dp.speciality_id = s.id
            JOIN clinics c ON dp.clinic_id = c.id
            WHERE dp.user_id = ?
        """, userId);
    }

    public void updateUserBasicProfile(Long userId, String fullName, String mobile, String city, String dob,
                                       String gender, String bloodGroup, String address, String emergencyContact) {
        jdbcTemplate.update("""
            UPDATE users SET
                full_name = COALESCE(?, full_name),
                mobile = COALESCE(?, mobile),
                city = COALESCE(?, city),
                dob = COALESCE(?, dob),
                gender = COALESCE(?, gender),
                blood_group = COALESCE(?, blood_group),
                address = COALESCE(?, address),
                emergency_contact = COALESCE(?, emergency_contact),
                updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
        """, fullName, mobile, city, dob, gender, bloodGroup, address, emergencyContact, userId);
    }

    public void upsertPatientProfile(Long userId, String bloodGroup, String allergies, String chronicConditions,
                                     String currentMedications, Double heightCm, Double weightKg,
                                     Integer bpSys, Integer bpDia, Integer pulseRate, Double tempF,
                                     Integer spo2Percent, String emergencyName, String emergencyPhone,
                                     String emergencyRelation) {
        jdbcTemplate.update("""
            INSERT INTO patient_profiles (user_id, blood_group, allergies, chronic_conditions, current_medications,
                                          height_cm, weight_kg, bp_systolic, bp_diastolic, pulse_rate, temperature_f, spo2_percent,
                                          emergency_name, emergency_phone, emergency_relation, vitals_updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
            ON CONFLICT(user_id) DO UPDATE SET
                blood_group = COALESCE(excluded.blood_group, blood_group),
                allergies = COALESCE(excluded.allergies, allergies),
                chronic_conditions = COALESCE(excluded.chronic_conditions, chronic_conditions),
                current_medications = COALESCE(excluded.current_medications, current_medications),
                height_cm = COALESCE(excluded.height_cm, height_cm),
                weight_kg = COALESCE(excluded.weight_kg, weight_kg),
                bp_systolic = COALESCE(excluded.bp_systolic, bp_systolic),
                bp_diastolic = COALESCE(excluded.bp_diastolic, bp_diastolic),
                pulse_rate = COALESCE(excluded.pulse_rate, pulse_rate),
                temperature_f = COALESCE(excluded.temperature_f, temperature_f),
                spo2_percent = COALESCE(excluded.spo2_percent, spo2_percent),
                emergency_name = COALESCE(excluded.emergency_name, emergency_name),
                emergency_phone = COALESCE(excluded.emergency_phone, emergency_phone),
                emergency_relation = COALESCE(excluded.emergency_relation, emergency_relation),
                vitals_updated_at = CURRENT_TIMESTAMP
        """, userId, bloodGroup, allergies, chronicConditions, currentMedications,
             heightCm, weightKg, bpSys, bpDia, pulseRate, tempF, spo2Percent,
             emergencyName, emergencyPhone, emergencyRelation);
    }
}
