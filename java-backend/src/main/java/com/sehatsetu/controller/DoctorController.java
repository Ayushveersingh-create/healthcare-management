package com.sehatsetu.controller;

import com.sehatsetu.service.DoctorService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller for doctor discovery, dynamic slot generation, schedule setup, and patient clinical views.
 */
@RestController
@RequestMapping("/api/doctors")
public class DoctorController {

    private final DoctorService doctorService;

    public DoctorController(DoctorService doctorService) {
        this.doctorService = doctorService;
    }

    @GetMapping({"", "/search"})
    public ResponseEntity<Map<String, Object>> searchDoctors(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long speciality_id,
            @RequestParam(required = false) String speciality,
            @RequestParam(required = false) String city,
            @RequestParam(required = false, defaultValue = "rating_desc") String sort_by) {
        return ResponseEntity.ok(doctorService.searchDoctors(search, q, speciality_id, speciality, city, sort_by));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getDoctorDetail(@PathVariable("id") Long id) {
        return ResponseEntity.ok(doctorService.getDoctorDetail(id));
    }

    @GetMapping("/{id}/slots")
    public ResponseEntity<Map<String, Object>> getDoctorSlots(
            @PathVariable("id") Long doctorId,
            @RequestParam String date) {
        return ResponseEntity.ok(doctorService.getAvailableSlots(doctorId, date));
    }

    @GetMapping({"/me/dashboard-stats", "/dashboard/stats"})
    public ResponseEntity<Map<String, Object>> getDoctorDashboardStats(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(doctorService.getDoctorDashboardStats(authHeader));
    }

    @GetMapping("/me/schedule")
    public ResponseEntity<Map<String, Object>> getMySchedule(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(doctorService.getMySchedule(authHeader));
    }

    @RequestMapping(value = "/me/schedule", method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<Map<String, Object>> updateMySchedule(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody Map<String, Object> req) {
        return ResponseEntity.ok(doctorService.updateMySchedule(authHeader, req));
    }

    @GetMapping("/me/blocked-dates")
    public ResponseEntity<Map<String, Object>> getMyBlockedDates(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(doctorService.getMyBlockedDates(authHeader));
    }

    @PostMapping("/me/blocked-dates")
    public ResponseEntity<Map<String, Object>> addBlockedDate(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody Map<String, Object> req) {
        return ResponseEntity.ok(doctorService.addBlockedDate(authHeader, req));
    }

    @DeleteMapping("/me/blocked-dates/{id}")
    public ResponseEntity<Map<String, Object>> deleteBlockedDate(
            @PathVariable("id") Long blockedId,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(doctorService.deleteBlockedDate(authHeader, blockedId));
    }

    @GetMapping("/me/patients")
    public ResponseEntity<Map<String, Object>> getMyPatients(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(doctorService.getMyPatients(authHeader));
    }

    @GetMapping("/patient-detail/{patient_id}")
    public ResponseEntity<Map<String, Object>> getDoctorPatientDetail(
            @PathVariable("patient_id") Long patientId,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(doctorService.getDoctorPatientDetail(authHeader, patientId));
    }
}
