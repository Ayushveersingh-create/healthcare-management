package com.sehatsetu.controller;

import com.sehatsetu.service.MedicalRecordService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller for clinical consultation records and digital prescriptions.
 */
@RestController
@RequestMapping({"/api/records", "/api/medical-records"})
public class MedicalRecordController {

    private final MedicalRecordService medicalRecordService;

    public MedicalRecordController(MedicalRecordService medicalRecordService) {
        this.medicalRecordService = medicalRecordService;
    }

    @PostMapping({"", "/consultation"})
    public ResponseEntity<Map<String, Object>> addConsultationRecord(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody Map<String, Object> req) {
        return ResponseEntity.ok(medicalRecordService.addConsultationRecord(authHeader, req));
    }

    @GetMapping({"", "/patient/{patient_id}"})
    public ResponseEntity<Map<String, Object>> getPatientRecords(
            @PathVariable(value = "patient_id", required = false) Long pathPatientId,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(medicalRecordService.getPatientRecords(authHeader, pathPatientId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getSingleRecord(
            @PathVariable("id") Long recordId,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return ResponseEntity.ok(medicalRecordService.getSingleRecord(authHeader, recordId));
    }
}
