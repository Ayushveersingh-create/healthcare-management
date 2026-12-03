package com.sehatsetu.controller;

import com.sehatsetu.service.AppointmentService;
import com.sehatsetu.service.DoctorService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST controller for appointment slots, booking, rescheduling, cancellation, and status updates.
 */
@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final DoctorService doctorService;

    public AppointmentController(AppointmentService appointmentService, DoctorService doctorService) {
        this.appointmentService = appointmentService;
        this.doctorService = doctorService;
    }

    @GetMapping("/slots")
    public ResponseEntity<Map<String, Object>> getAvailableSlots(
            @RequestParam Long doctor_id,
            @RequestParam String date) {
        return ResponseEntity.ok(doctorService.getAvailableSlots(doctor_id, date));
    }

    @PostMapping("/book")
    public ResponseEntity<Map<String, Object>> bookAppointment(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody Map<String, Object> req) {
        return ResponseEntity.ok(appointmentService.bookAppointment(authHeader, req));
    }

    @RequestMapping(value = {"/reschedule", "/{id}/reschedule"}, method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<Map<String, Object>> rescheduleAppointment(
            @PathVariable(value = "id", required = false) Long pathAptId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody Map<String, Object> req) {
        return ResponseEntity.ok(appointmentService.rescheduleAppointment(authHeader, pathAptId, req));
    }

    @RequestMapping(value = {"/cancel", "/{id}/cancel"}, method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<Map<String, Object>> cancelAppointment(
            @PathVariable(value = "id", required = false) Long pathAptId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody(required = false) Map<String, Object> req) {
        return ResponseEntity.ok(appointmentService.cancelAppointment(authHeader, pathAptId, req));
    }

    @RequestMapping(value = {"/status", "/{id}/status"}, method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<Map<String, Object>> updateAppointmentStatus(
            @PathVariable(value = "id", required = false) Long pathAptId,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody Map<String, Object> req) {
        return ResponseEntity.ok(appointmentService.updateAppointmentStatus(authHeader, pathAptId, req));
    }

    @GetMapping("/my")
    public ResponseEntity<List<Map<String, Object>>> getMyAppointments(
            @RequestParam(required = false, defaultValue = "all") String tab,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(appointmentService.getMyAppointments(authHeader, tab));
    }
}
