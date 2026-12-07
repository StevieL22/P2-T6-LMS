package com.revature.lms.review.integration;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * The same full flow on real PostgreSQL: a FRESH database lms_m5_reviews_it is created for every run,
 * ALL Flyway migrations run (V1, V2, V6_x, V7, V8, V8_1, V8_2) and Hibernate VALIDATES every entity
 * against them - this proves the Review entity matches V1 + V6_2 + V8 + V8_1 exactly.
 * Runs only when POSTGRES_PASSWORD is set (never touches lms / lms_dev).
 * Optional: POSTGRES_HOST (localhost), POSTGRES_PORT (5432), POSTGRES_USER (postgres).
 */
@EnabledIfEnvironmentVariable(named = "POSTGRES_PASSWORD", matches = ".+")
class ReviewFlowPostgresIntegrationTest extends ReviewFlowScenario {

    static final String DATABASE = "lms_m5_reviews_it";

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) throws SQLException {
        String server = "jdbc:postgresql://" + env("POSTGRES_HOST", "localhost") + ":" + env("POSTGRES_PORT", "5432") + "/";
        String user = env("POSTGRES_USER", "postgres");
        String password = System.getenv("POSTGRES_PASSWORD");
        try (Connection c = DriverManager.getConnection(server + "postgres", user, password);
             Statement s = c.createStatement()) {
            s.execute("DROP DATABASE IF EXISTS " + DATABASE + " WITH (FORCE)");
            s.execute("CREATE DATABASE " + DATABASE);
        }
        registry.add("spring.datasource.url", () -> server + DATABASE);
        registry.add("spring.datasource.username", () -> user);
        registry.add("spring.datasource.password", () -> password);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.flyway.schemas", () -> "monolith");
        registry.add("spring.flyway.default-schema", () -> "monolith");
    }

    @Override
    protected void ensureForeignTables() {
        // V1 created monolith.course and monolith.enrollment
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
