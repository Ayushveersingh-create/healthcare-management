package com.sehatsetu.controller;

import com.sehatsetu.service.MetaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * REST controller for public metadata (platform config, specialities, clinics, and JDBC health).
 */
@RestController
@RequestMapping("/api")
public class MetaController {

    private final MetaService metaService;

    public MetaController(MetaService metaService) {
        this.metaService = metaService;
    }

    @GetMapping("/config")
    public ResponseEntity<Map<String, Object>> getConfig() {
        return ResponseEntity.ok(metaService.getConfig());
    }

    @GetMapping({"/specialities", "/meta/specialities"})
    public ResponseEntity<Map<String, Object>> getSpecialities() {
        return ResponseEntity.ok(metaService.getSpecialities());
    }

    @GetMapping({"/clinics", "/meta/clinics"})
    public ResponseEntity<Map<String, Object>> getClinics() {
        return ResponseEntity.ok(metaService.getClinics());
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> getHealth() {
        return ResponseEntity.ok(metaService.checkDatabaseHealth());
    }
}
