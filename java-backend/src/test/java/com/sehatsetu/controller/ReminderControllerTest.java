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

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Appointment Reminder System Integration Tests")
@SuppressWarnings("null")
class ReminderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Full Reminder Flow: Book -> Doctor sends reminder -> Patient sees date/time & confirms attendance")
    void testAppointmentReminderEndToEndFlow() throws Exception {
        jdbcTemplate.update("DELETE FROM medical_records WHERE appointment_id IN (SELECT id FROM appointments WHERE reason_for_visit = 'Reminder System E2E Test')");
        jdbcTemplate.update("DELETE FROM feedback WHERE appointment_id IN (SELECT id FROM appointments WHERE reason_for_visit = 'Reminder System E2E Test')");
        jdbcTemplate.update("DELETE FROM appointment_reminders WHERE appointment_id IN (SELECT id FROM appointments WHERE reason_for_visit = 'Reminder System E2E Test')");
        jdbcTemplate.update("DELETE FROM appointments WHERE reason_for_visit = 'Reminder System E2E Test'");

        List<Map<String, Object>> pats = jdbcTemplate.queryForList("SELECT id, email FROM users WHERE role = 'PATIENT' LIMIT 1");
        List<Map<String, Object>> docs = jdbcTemplate.queryForList(
                "SELECT dp.id as doc_id, u.id as user_id, u.email FROM doctor_profiles dp JOIN users u ON dp.user_id = u.id LIMIT 1");

        Long patientId = ((Number) pats.get(0).get("id")).longValue();
        String patientToken = JwtUtil.generateToken(patientId, (String) pats.get(0).get("email"), "PATIENT");

        Long doctorId = ((Number) docs.get(0).get("doc_id")).longValue();
        Long docUserId = ((Number) docs.get(0).get("user_id")).longValue();
        String doctorToken = JwtUtil.generateToken(docUserId, (String) docs.get(0).get("email"), "DOCTOR");

        String bookDate = LocalDate.now().plusDays(1).toString();
        Map<String, Object> bookReq = Map.of(
                "doctor_id", doctorId,
                "appointment_date", bookDate,
                "appointment_time", "16:30",
                "mode", "IN_CLINIC",
                "reason_for_visit", "Reminder System E2E Test"
        );

        MvcResult bookResult = mockMvc.perform(post("/api/appointments/book")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bookReq)))
                .andExpect(status().isOk())
                .andReturn();

        Long aptId = ((Number) objectMapper.readValue(bookResult.getResponse().getContentAsString(), Map.class)
                .get("appointment_id")).longValue();

        // Doctor sends manual reminder notification to patient
        mockMvc.perform(post("/api/reminders/send/{appointmentId}", aptId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.reminder_status", is("SENT")));

        // Patient lists upcoming reminders and verifies date/time + SENT status
        MvcResult remRes = mockMvc.perform(get("/api/reminders/my")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.reminders[?(@.appointment_id == " + aptId + ")].appointment_date", contains(bookDate)))
                .andExpect(jsonPath("$.reminders[?(@.appointment_id == " + aptId + ")].appointment_time_12h", contains("04:30 PM")))
                .andExpect(jsonPath("$.reminders[?(@.appointment_id == " + aptId + ")].status", contains("SENT")))
                .andReturn();

        Long reminderId = jdbcTemplate.queryForObject(
                "SELECT id FROM appointment_reminders WHERE appointment_id = ?",
                Long.class, aptId
        );

        // Patient confirms attendance
        mockMvc.perform(put("/api/reminders/{id}/confirm", reminderId)
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.status", is("CONFIRMED")))
                .andExpect(jsonPath("$.patient_confirmation", is("CONFIRMED")));

        // Clean up test appointment
        jdbcTemplate.update("DELETE FROM appointment_reminders WHERE appointment_id = ?", aptId);
        jdbcTemplate.update("DELETE FROM appointments WHERE id = ?", aptId);
    }

    @Test
    @DisplayName("POST /api/reminders/send/{id} - Patient cannot trigger reminders (403)")
    void testPatientCannotSendReminder() throws Exception {
        String patToken = JwtUtil.generateToken(99L, "pat@test.local", "PATIENT");
        mockMvc.perform(post("/api/reminders/send/1")
                        .header("Authorization", "Bearer " + patToken))
                .andExpect(status().isForbidden());
    }
}
