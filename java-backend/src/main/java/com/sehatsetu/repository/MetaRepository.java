package com.sehatsetu.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * JDBC Data Access Object (DAO) for platform metadata (specialities and clinics).
 */
@Repository
@SuppressWarnings("null")
public class MetaRepository {

    private final JdbcTemplate jdbcTemplate;

    public MetaRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> findAllSpecialities() {
        return jdbcTemplate.queryForList("SELECT id, name, icon, description FROM specialities ORDER BY name ASC");
    }

    public List<Map<String, Object>> findAllClinics() {
        return jdbcTemplate.queryForList("SELECT id, name, city, address, phone, email FROM clinics ORDER BY name ASC");
    }
}
