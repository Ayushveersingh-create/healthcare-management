package com.sehatsetu.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * JDBC Data Access Object (DAO) for doctor profiles, schedules, blocked dates, and clinical patient lookups.
 */
@Repository
@SuppressWarnings("null")
public class DoctorRepository {

    private final JdbcTemplate jdbcTemplate;

    public DoctorRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> searchVerifiedDoctors(String searchTerm, Long specialityId, String speciality,
                                                           String city, String sortBy) {
        StringBuilder sql = new StringBuilder("""
            SELECT dp.id as doctor_id, dp.id as id, u.full_name, u.email, u.mobile, u.city as user_city,
                   s.id as speciality_id, s.name as speciality_name, s.name as speciality, s.icon as speciality_icon,
                   c.id as clinic_id, c.name as clinic_name, c.name as hospital_clinic, c.address as clinic_address, c.city as clinic_city, c.city as city,
                   dp.qualifications, dp.experience_years, dp.consultation_fee, dp.about, dp.about as bio,
                   dp.registration_number, dp.verification_status, dp.avg_rating as rating, dp.avg_rating, dp.total_reviews as review_count, dp.total_reviews
            FROM doctor_profiles dp
            JOIN users u ON dp.user_id = u.id
            JOIN specialities s ON dp.speciality_id = s.id
            JOIN clinics c ON dp.clinic_id = c.id
            WHERE u.status = 'ACTIVE' AND dp.verification_status = 'VERIFIED'
        """);

        List<Object> params = new ArrayList<>();

        if (searchTerm != null && !searchTerm.trim().isEmpty()) {
            sql.append(" AND (LOWER(u.full_name) LIKE ? OR LOWER(s.name) LIKE ? OR LOWER(c.name) LIKE ?)");
            String term = "%" + searchTerm.trim().toLowerCase() + "%";
            params.add(term);
            params.add(term);
            params.add(term);
        }

        if (specialityId != null && specialityId > 0) {
            sql.append(" AND dp.speciality_id = ?");
            params.add(specialityId);
        } else if (speciality != null && !speciality.trim().isEmpty() && !"ALL".equalsIgnoreCase(speciality)) {
            sql.append(" AND LOWER(s.name) = LOWER(?)");
            params.add(speciality.trim());
        }

        if (city != null && !city.trim().isEmpty() && !"ALL".equalsIgnoreCase(city)) {
            sql.append(" AND (LOWER(c.city) = LOWER(?) OR LOWER(u.city) = LOWER(?))");
            params.add(city.trim());
            params.add(city.trim());
        }

        if ("fee_asc".equalsIgnoreCase(sortBy)) {
            sql.append(" ORDER BY dp.consultation_fee ASC");
        } else if ("exp_desc".equalsIgnoreCase(sortBy)) {
            sql.append(" ORDER BY dp.experience_years DESC");
        } else {
            sql.append(" ORDER BY dp.avg_rating DESC, dp.total_reviews DESC");
        }

        return jdbcTemplate.queryForList(sql.toString(), params.toArray());
    }

    public List<Map<String, Object>> findDoctorDetailById(Long id) {
        return jdbcTemplate.queryForList("""
            SELECT dp.id as doctor_id, dp.id as id, u.full_name, u.email, u.mobile, u.city as user_city,
                   s.id as speciality_id, s.name as speciality_name, s.name as speciality, s.icon as speciality_icon,
                   c.id as clinic_id, c.name as clinic_name, c.name as hospital_clinic, c.address as clinic_address, c.city as clinic_city, c.city as city,
                   dp.qualifications, dp.experience_years, dp.consultation_fee, dp.about, dp.about as bio,
                   dp.registration_number, dp.verification_status, dp.avg_rating as rating, dp.avg_rating, dp.total_reviews as review_count, dp.total_reviews
            FROM doctor_profiles dp
            JOIN users u ON dp.user_id = u.id
            JOIN specialities s ON dp.speciality_id = s.id
            JOIN clinics c ON dp.clinic_id = c.id
            WHERE dp.id = ?
        """, id);
    }

    public Long findDoctorIdByUserId(Long userId) {
        List<Map<String, Object>> list = jdbcTemplate.queryForList(
                "SELECT id FROM doctor_profiles WHERE user_id = ?",
                userId
        );
        if (list.isEmpty()) {
            return null;
        }
        return ((Number) list.get(0).get("id")).longValue();
    }

    public Long findClinicIdByDoctorId(Long doctorId) {
        List<Map<String, Object>> list = jdbcTemplate.queryForList(
                "SELECT clinic_id FROM doctor_profiles WHERE id = ?",
                doctorId
        );
        if (list.isEmpty()) {
            return null;
        }
        return ((Number) list.get(0).get("clinic_id")).longValue();
    }

    public List<Map<String, Object>> findSchedulesByDoctorId(Long doctorId) {
        return jdbcTemplate.queryForList(
                "SELECT day_of_week, start_time, end_time, slot_duration_mins, break_start, break_end, is_available FROM doctor_schedules WHERE doctor_id = ? ORDER BY day_of_week ASC",
                doctorId
        );
    }

    public List<Map<String, Object>> findAllScheduleColumnsByDoctorId(Long doctorId) {
        return jdbcTemplate.queryForList(
                "SELECT * FROM doctor_schedules WHERE doctor_id = ? ORDER BY day_of_week ASC",
                doctorId
        );
    }

    public List<Map<String, Object>> findAvailableScheduleForDay(Long doctorId, int dayOfWeek) {
        return jdbcTemplate.queryForList(
                "SELECT * FROM doctor_schedules WHERE doctor_id = ? AND day_of_week = ? AND is_available = 1",
                doctorId, dayOfWeek
        );
    }

    public void upsertSchedule(Long doctorId, int dayOfWeek, String startTime, String endTime,
                               int duration, String breakStart, String breakEnd, int isAvailable) {
        jdbcTemplate.update("""
            INSERT INTO doctor_schedules (doctor_id, day_of_week, start_time, end_time, slot_duration_mins, break_start, break_end, is_available)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(doctor_id, day_of_week) DO UPDATE SET
                start_time = excluded.start_time,
                end_time = excluded.end_time,
                slot_duration_mins = excluded.slot_duration_mins,
                break_start = excluded.break_start,
                break_end = excluded.break_end,
                is_available = excluded.is_available
        """, doctorId, dayOfWeek, startTime, endTime, duration, breakStart, breakEnd, isAvailable);
    }

    public boolean isDateBlocked(Long doctorId, String date) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM doctor_blocked_dates WHERE doctor_id = ? AND blocked_date = ?",
                Integer.class, doctorId, date
        );
        return count != null && count > 0;
    }

    public List<Map<String, Object>> findBlockedDatesByDoctorId(Long doctorId) {
        return jdbcTemplate.queryForList(
                "SELECT * FROM doctor_blocked_dates WHERE doctor_id = ? ORDER BY blocked_date ASC",
                doctorId
        );
    }

    public void addBlockedDate(Long doctorId, String blockedDate, String reason) {
        jdbcTemplate.update(
                "INSERT OR IGNORE INTO doctor_blocked_dates (doctor_id, blocked_date, reason) VALUES (?, ?, ?)",
                doctorId, blockedDate, reason
        );
    }

    public void deleteBlockedDate(Long blockedId, Long doctorId) {
        jdbcTemplate.update(
                "DELETE FROM doctor_blocked_dates WHERE id = ? AND doctor_id = ?",
                blockedId, doctorId
        );
    }

    public int countTodayAppointments(Long doctorId, String todayStr) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM appointments WHERE doctor_id = ? AND appointment_date = ? AND status NOT IN ('CANCELLED', 'REJECTED')",
                Integer.class, doctorId, todayStr
        );
        return count != null ? count : 0;
    }

    public int countUpcomingAppointments(Long doctorId, String todayStr) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM appointments WHERE doctor_id = ? AND appointment_date >= ? AND status NOT IN ('CANCELLED', 'REJECTED', 'COMPLETED')",
                Integer.class, doctorId, todayStr
        );
        return count != null ? count : 0;
    }

    public int countCompletedAppointments(Long doctorId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM appointments WHERE doctor_id = ? AND status = 'COMPLETED'",
                Integer.class, doctorId
        );
        return count != null ? count : 0;
    }

    public int countDistinctPatients(Long doctorId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(DISTINCT patient_id) FROM appointments WHERE doctor_id = ?",
                Integer.class, doctorId
        );
        return count != null ? count : 0;
    }

    public List<Map<String, Object>> findRatingMeta(Long doctorId) {
        return jdbcTemplate.queryForList(
                "SELECT avg_rating, total_reviews FROM doctor_profiles WHERE id = ?",
                doctorId
        );
    }

    public List<Map<String, Object>> findNextAppointment(Long doctorId, String todayStr) {
        return jdbcTemplate.queryForList("""
            SELECT a.*, u.full_name as patient_name, u.gender as patient_gender, u.city as patient_city
            FROM appointments a
            JOIN users u ON a.patient_id = u.id
            WHERE a.doctor_id = ? AND a.appointment_date >= ? AND a.status NOT IN ('CANCELLED', 'REJECTED', 'COMPLETED')
            ORDER BY a.appointment_date ASC, a.appointment_time ASC
            LIMIT 1
        """, doctorId, todayStr);
    }

    public List<Map<String, Object>> findPatientsByDoctorId(Long doctorId) {
        return jdbcTemplate.queryForList("""
            SELECT DISTINCT u.id as patient_id, u.id as id, u.full_name, u.email, u.mobile, u.city, u.gender, u.blood_group,
                   COUNT(a.id) as total_visits, COUNT(a.id) as total_appointments, MAX(a.appointment_date) as last_visit_date, MAX(a.appointment_date) as last_consultation_date
            FROM appointments a
            JOIN users u ON a.patient_id = u.id
            WHERE a.doctor_id = ?
            GROUP BY u.id
            ORDER BY last_visit_date DESC
        """, doctorId);
    }

    public boolean hasDoctorAppointmentWithPatient(Long doctorId, Long patientId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM appointments WHERE doctor_id = ? AND patient_id = ?",
                Integer.class, doctorId, patientId
        );
        return count != null && count > 0;
    }
}
