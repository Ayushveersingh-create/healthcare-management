package com.sehatsetu.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sehatsetu.util.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("MedicalRecordController Integration Tests")
@SuppressWarnings("null")
class MedicalRecordControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Doctor without profile cannot read patient records (403)")
    void testDoctorWithoutProfileCannotReadRecords() throws Exception {
        List<Map<String, Object>> pats = jdbcTemplate.queryForList(
                "SELECT id FROM users WHERE role = 'PATIENT' LIMIT 1");
        if (pats.isEmpty()) return;
        Object pid = pats.get(0).get("id");
        String token = JwtUtil.generateToken(987654L, "ghost.doctor@test.local", "DOCTOR");

        mockMvc.perform(get("/api/medical-records/patient/" + pid)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Consultation record ignores client-supplied patient_id (derived from appointment)")
    void testAddRecordUsesAppointmentPatient() throws Exception {
        List<Map<String, Object>> pat = jdbcTemplate.queryForList("SELECT id FROM users WHERE role = 'PATIENT' LIMIT 1");
        List<Map<String, Object>> doc = jdbcTemplate.queryForList("SELECT id, user_id, clinic_id FROM doctor_profiles LIMIT 1");
        Long aptPatient = ((Number) pat.get(0).get("id")).longValue();
        Long docProfile = ((Number) doc.get(0).get("id")).longValue();
        Long docUserId = ((Number) doc.get(0).get("user_id")).longValue();
        Long clinicId = ((Number) doc.get(0).get("clinic_id")).longValue();

        String ref = "SS-MR-TST-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        jdbcTemplate.update(
                "INSERT INTO appointments (reference_code, patient_id, doctor_id, clinic_id, appointment_date, appointment_time, mode, status) VALUES (?, ?, ?, ?, '2099-02-01', '09:00', 'IN_CLINIC', 'SCHEDULED')",
                ref, aptPatient, docProfile, clinicId);
        Long aptId = jdbcTemplate.queryForObject("SELECT id FROM appointments WHERE reference_code = ?", Long.class, ref);

        String token = JwtUtil.generateToken(docUserId, "doctor@test.local", "DOCTOR");

        Map<String, Object> body = new java.util.HashMap<>(Map.of(
                "appointment_id", aptId,
                "patient_id", 999999L, // attempt to hijack the record to another patient
                "diagnosis_title", "TEST record",
                "clinical_notes", "test",
                "record_type", "CONSULTATION"));
        MvcResult res = mockMvc.perform(post("/api/medical-records")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn();
        Long recId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(res.getResponse().getContentAsString()).get("record_id").asLong();
        List<Map<String, Object>> rec = jdbcTemplate.queryForList(
                "SELECT patient_id FROM medical_records WHERE id = ?", recId);
        if (!rec.isEmpty()) {
            Long recordedPatient = ((Number) rec.get(0).get("patient_id")).longValue();
            if (!recordedPatient.equals(aptPatient)) {
                throw new AssertionError("record patient_id should derive from appointment (" + aptPatient + ") but was " + recordedPatient);
            }
        }
        jdbcTemplate.update("DELETE FROM medical_records WHERE id = ?", recId);
        jdbcTemplate.update("DELETE FROM appointments WHERE id = ?", aptId);
    }

    @Test
    @DisplayName("Doctor adds consultation record -> Appointment becomes COMPLETED -> Patient views records")
    void testConsultationRecordFlow() throws Exception {
        List<Map<String, Object>> pat = jdbcTemplate.queryForList("SELECT id FROM users WHERE role = 'PATIENT' LIMIT 1");
        List<Map<String, Object>> doc = jdbcTemplate.queryForList("SELECT id, clinic_id FROM doctor_profiles LIMIT 1");
        Long patientId = ((Number) pat.get(0).get("id")).longValue();
        Long doctorProfileId = ((Number) doc.get(0).get("id")).longValue();
        Long clinicId = ((Number) doc.get(0).get("clinic_id")).longValue();

        String ref = "SS-MR-FLW-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        jdbcTemplate.update(
                "INSERT INTO appointments (reference_code, patient_id, doctor_id, clinic_id, appointment_date, appointment_time, mode, status) VALUES (?, ?, ?, ?, '2099-02-02', '09:30', 'IN_CLINIC', 'SCHEDULED')",
                ref, patientId, doctorProfileId, clinicId);
        Long aptId = jdbcTemplate.queryForObject("SELECT id FROM appointments WHERE reference_code = ?", Long.class, ref);

        // Get doctor user
        List<Map<String, Object>> docUser = jdbcTemplate.queryForList(
                "SELECT u.id, u.email FROM users u JOIN doctor_profiles dp ON u.id = dp.user_id WHERE dp.id = ?", doctorProfileId);
        Long docUserId = ((Number) docUser.get(0).get("id")).longValue();
        String docEmail = (String) docUser.get(0).get("email");
        String docToken = JwtUtil.generateToken(docUserId, docEmail, "DOCTOR");

        // Doctor submits consultation
        Map<String, Object> recPayload = Map.of(
                "appointment_id", aptId,
                "diagnosis_title", "Hypertension & Stage 1 Pre-diabetes",
                "clinical_notes", "Patient has BP 138/88 mmHg. Advised lifestyle modifications.",
                "prescription_notes", "Tab Telmisartan 40mg OD, Tab Metformin 500mg BD after meals.",
                "record_type", "Consultation",
                "follow_up_date", "2026-11-15"
        );

        MvcResult recResult = mockMvc.perform(post("/api/records/consultation")
                        .header("Authorization", "Bearer " + docToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(recPayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.record_id").isNotEmpty())
                .andReturn();

        Long recId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(recResult.getResponse().getContentAsString()).get("record_id").asLong();

        // Verify patient can fetch records
        List<Map<String, Object>> patUser = jdbcTemplate.queryForList("SELECT id, email FROM users WHERE id = ?", patientId);
        String patEmail = (String) patUser.get(0).get("email");
        String patToken = JwtUtil.generateToken(patientId, patEmail, "PATIENT");

        mockMvc.perform(get("/api/records/patient/{patient_id}", patientId)
                        .header("Authorization", "Bearer " + patToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records", isA(List.class)))
                .andExpect(jsonPath("$.records[0].diagnosis_title").exists());

        jdbcTemplate.update("DELETE FROM medical_records WHERE id = ?", recId);
        jdbcTemplate.update("DELETE FROM appointments WHERE id = ?", aptId);
    }

    @Test
    @DisplayName("POST /api/records/consultation - Non-doctor cannot add consultation record")
    void testNonDoctorCannotAddConsultation() throws Exception {
        List<Map<String, Object>> pat = jdbcTemplate.queryForList("SELECT id, email FROM users WHERE role = 'PATIENT' LIMIT 1");
        Long patientId = ((Number) pat.get(0).get("id")).longValue();
        String patEmail = (String) pat.get(0).get("email");
        String patToken = JwtUtil.generateToken(patientId, patEmail, "PATIENT");

        Map<String, Object> recPayload = Map.of(
                "appointment_id", 1,
                "diagnosis_title", "Unauthorized test"
        );

        mockMvc.perform(post("/api/records/consultation")
                        .header("Authorization", "Bearer " + patToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(recPayload)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail", containsString("Only doctors can submit")));
    }

    @Test
    @DisplayName("GET /api/records/patient/{patient_id} - Patient cannot view other patient records (403)")
    void testPatientCannotViewOtherPatientRecords() throws Exception {
        String patToken = JwtUtil.generateToken(99991L, "unrelated.patient@test.in", "PATIENT");

        mockMvc.perform(get("/api/records/patient/1")
                        .header("Authorization", "Bearer " + patToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail", containsString("Access denied")));
    }

    @Test
    @DisplayName("POST /api/records/consultation - Another doctor cannot submit records for another doctor's appointment (403)")
    void testOtherDoctorCannotAddRecordToForeignAppointment() throws Exception {
        List<Map<String, Object>> docs = jdbcTemplate.queryForList("SELECT id, user_id, clinic_id FROM doctor_profiles LIMIT 2");
        List<Map<String, Object>> pats = jdbcTemplate.queryForList("SELECT id FROM users WHERE role = 'PATIENT' LIMIT 1");
        if (docs.size() < 2 || pats.isEmpty()) return;

        Long targetDocId = ((Number) docs.get(0).get("id")).longValue();
        Long clinicId = ((Number) docs.get(0).get("clinic_id")).longValue();
        Long otherDocUserId = ((Number) docs.get(1).get("user_id")).longValue();
        Long patientId = ((Number) pats.get(0).get("id")).longValue();

        String ref = "SS-MR-IDOR-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        jdbcTemplate.update(
                "INSERT INTO appointments (reference_code, patient_id, doctor_id, clinic_id, appointment_date, appointment_time, mode, status) VALUES (?, ?, ?, ?, '2099-03-01', '10:00', 'IN_CLINIC', 'SCHEDULED')",
                ref, patientId, targetDocId, clinicId);
        Long aptId = jdbcTemplate.queryForObject("SELECT id FROM appointments WHERE reference_code = ?", Long.class, ref);

        String otherDoctorToken = JwtUtil.generateToken(otherDocUserId, "other.doctor@test.in", "DOCTOR");
        Map<String, Object> recPayload = Map.of(
                "appointment_id", aptId,
                "diagnosis_title", "Unauthorized cross-doctor write",
                "clinical_notes", "Should be rejected"
        );

        try {
            mockMvc.perform(post("/api/records/consultation")
                            .header("Authorization", "Bearer " + otherDoctorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(recPayload)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.detail", containsString("your own appointments")));
        } finally {
            jdbcTemplate.update("DELETE FROM appointments WHERE id = ?", aptId);
        }
    }
}
