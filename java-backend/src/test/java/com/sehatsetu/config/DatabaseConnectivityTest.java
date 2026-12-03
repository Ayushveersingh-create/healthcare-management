package com.sehatsetu.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DisplayName("SQLite JDBC Connectivity & Schema Verification Tests")
class DatabaseConnectivityTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Should establish valid JDBC connection to SQLite database")
    void testJdbcSqliteConnection() throws Exception {
        assertNotNull(dataSource, "DataSource bean must be initialized");
        try (Connection conn = dataSource.getConnection()) {
            assertNotNull(conn);
            assertTrue(conn.isValid(2), "JDBC connection should be valid");
            DatabaseMetaData meta = conn.getMetaData();
            assertTrue(meta.getDatabaseProductName().toLowerCase().contains("sqlite"),
                    "Expected SQLite database product name");
        }
    }

    @Test
    @DisplayName("Should contain all core domain tables including appointment_reminders")
    void testCoreSchemaTablesExist() {
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT name FROM sqlite_master WHERE type='table'",
                String.class
        );
        assertTrue(tables.containsAll(List.of(
                "users", "specialities", "clinics", "doctor_profiles",
                "doctor_schedules", "doctor_blocked_dates", "patient_profiles",
                "appointments", "appointment_reminders", "medical_records",
                "feedback", "notifications", "audit_logs", "system_settings"
        )));
    }
}
