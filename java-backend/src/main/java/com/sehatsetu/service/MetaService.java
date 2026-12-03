package com.sehatsetu.service;

import com.sehatsetu.repository.MetaRepository;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Business logic for public platform configuration, specialities, clinics, and JDBC health checks.
 */
@Service
public class MetaService {

    private final MetaRepository metaRepository;
    private final DataSource dataSource;

    public MetaService(MetaRepository metaRepository, DataSource dataSource) {
        this.metaRepository = metaRepository;
        this.dataSource = dataSource;
    }

    public Map<String, Object> getConfig() {
        Map<String, Object> config = new HashMap<>();
        config.put("platform_name", "SehatSetu");
        config.put("tagline", "Better Care. Simpler Healthcare.");
        config.put("currency", "₹");
        config.put("currency_code", "INR");
        config.put("timezone", "Asia/Kolkata (IST)");
        config.put("support_phone", "+91 1800 202 7788");
        config.put("version", "2.0");
        return config;
    }

    public Map<String, Object> getSpecialities() {
        List<Map<String, Object>> list = metaRepository.findAllSpecialities();
        return Map.of("specialities", list, "count", list.size());
    }

    public Map<String, Object> getClinics() {
        List<Map<String, Object>> list = metaRepository.findAllClinics();
        return Map.of("clinics", list, "count", list.size());
    }

    /**
     * Verifies live Java JDBC connectivity with SQLite via DataSource.
     */
    public Map<String, Object> checkDatabaseHealth() {
        try (Connection conn = dataSource.getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            return Map.of(
                    "status", "UP",
                    "database", meta.getDatabaseProductName(),
                    "version", meta.getDatabaseProductVersion(),
                    "driver", meta.getDriverName(),
                    "valid", conn.isValid(2)
            );
        } catch (Exception e) {
            return Map.of("status", "DOWN", "error", e.getMessage());
        }
    }
}
