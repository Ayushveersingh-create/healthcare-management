package com.sehatsetu.controller;

import com.sehatsetu.service.AdminService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller for platform administration: KPIs, analytics, moderation, settings, and audit logs.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping({"/stats", "/kpis"})
    public ResponseEntity<Map<String, Object>> getKPIs(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(adminService.getKPIs(authHeader));
    }

    @GetMapping("/analytics")
    public ResponseEntity<Map<String, Object>> getAnalytics(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(adminService.getAnalytics(authHeader));
    }

    @GetMapping("/users")
    public ResponseEntity<Map<String, Object>> getUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(adminService.getUsers(authHeader, search, role, status));
    }

    @RequestMapping(value = "/users/{id}/status", method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<Map<String, Object>> updateUserStatus(
            @PathVariable("id") Long userId,
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(adminService.updateUserStatus(authHeader, userId, body));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Map<String, Object>> deleteUser(
            @PathVariable("id") Long userId,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(adminService.deleteUser(authHeader, userId));
    }

    @GetMapping("/doctors")
    public ResponseEntity<Map<String, Object>> getDoctors(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(adminService.getDoctors(authHeader));
    }

    @RequestMapping(value = "/doctors/{id}/verification", method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<Map<String, Object>> updateDoctorVerification(
            @PathVariable("id") Long doctorId,
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(adminService.updateDoctorVerification(authHeader, doctorId, body));
    }

    @GetMapping("/appointments")
    public ResponseEntity<Map<String, Object>> getAllAppointments(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long doctor_id,
            @RequestParam(required = false) Long patient_id,
            @RequestParam(required = false) String date,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(adminService.getAllAppointments(authHeader, search, status, doctor_id, patient_id, date));
    }

    @GetMapping("/settings")
    public ResponseEntity<Map<String, Object>> getSettings(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(adminService.getSettings(authHeader));
    }

    @RequestMapping(value = "/settings", method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<Map<String, Object>> updateSettings(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(adminService.updateSettings(authHeader, body));
    }

    @GetMapping({"/activity-logs", "/audit-trail"})
    public ResponseEntity<Map<String, Object>> getAuditTrail(
            @RequestParam(required = false) Integer limit,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(adminService.getAuditTrail(authHeader, limit));
    }
}
