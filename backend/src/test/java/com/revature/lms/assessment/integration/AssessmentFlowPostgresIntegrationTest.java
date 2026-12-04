package com.revature.lms.assessment.integration;

import com.revature.lms.assessment.domain.enums.UserRole;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The main flow again, on REAL PostgreSQL: Flyway builds the schema from V1 + my V5_x migrations, Hibernate
 * validates the entities against it (like the dev profile), and every request COMMITS - so the database's own
 * CHECK / UNIQUE / FOREIGN KEY rules are exercised by real HTTP calls.
 *
 * Own database lms_m5_it (created if missing, wiped and migrated when the test starts) - never lms_dev.
 * Runs only when POSTGRES_PASSWORD is set (like AssessmentSchemaPostgresTest); otherwise reported as skipped.
 */
@EnabledIfEnvironmentVariable(named = "POSTGRES_PASSWORD", matches = ".+")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5432/" + AssessmentFlowPostgresIntegrationTest.DATABASE,
        "spring.datasource.driver-class-name=org.postgresql.Driver",
        "spring.datasource.username=${POSTGRES_USERNAME:postgres}",
        "spring.datasource.password=${POSTGRES_PASSWORD}",
        "spring.flyway.enabled=true",
        "spring.flyway.schemas=monolith",
        "spring.flyway.default-schema=monolith",
        "spring.flyway.clean-disabled=false",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.default_schema=monolith"
})
class AssessmentFlowPostgresIntegrationTest extends IntegrationTestSupport {

    static final String DATABASE = "lms_m5_it";

    @TestConfiguration
    static class CleanThenMigrate {
        @Bean
        FlywayMigrationStrategy cleanThenMigrate() {
            return flyway -> {
                flyway.clean();
                flyway.migrate();
            };
        }
    }

    @BeforeAll
    static void createTestDatabaseIfMissing() throws SQLException {
        String user = System.getenv().getOrDefault("POSTGRES_USERNAME", "postgres");
        try (Connection connection = DriverManager.getConnection("jdbc:postgresql://localhost:5432/postgres", user,
                System.getenv("POSTGRES_PASSWORD"));
             Statement statement = connection.createStatement();
             ResultSet exists = statement.executeQuery("SELECT 1 FROM pg_database WHERE datname = '" + DATABASE + "'")) {
            if (!exists.next()) {
                statement.execute("CREATE DATABASE " + DATABASE);
            }
        }
    }

    /** Real V1 rows (users, courses, enrolments) with the same ids the tokens use. */
    @Override
    @BeforeEach
    protected void resetDataAndClock() {
        CLOCK.set(START);
        jdbc.execute("TRUNCATE monolith.\"user\", monolith.course RESTART IDENTITY CASCADE");
        for (long id : new long[] {ADMIN, TRAINER, OTHER_TRAINER, LEARNER, OTHER_LEARNER, NOT_ENROLLED, DROPPED}) {
            jdbc.update("INSERT INTO monolith.\"user\" (user_id, email, password_hash, first_name, last_name) "
                    + "VALUES (?, ?, 'not-a-real-hash', 'Test', 'User')", id, "user" + id + "@m5-it.test");
        }
        jdbc.update("INSERT INTO monolith.course (course_id, trainer_id, name, status) VALUES "
                + "(1, 5, 'Java Fundamentals', 'PUBLISHED'), (2, 6, 'Spring Boot REST APIs', 'PUBLISHED')");
        jdbc.update("INSERT INTO monolith.enrollment (user_id, course_id, status) VALUES "
                + "(7, 1, 'ACTIVE'), (8, 1, 'ACTIVE'), (10, 1, 'DROPPED')");
    }

    @Test
    void theWholeFlowWorksOnPostgres() throws Exception {
        long quizId = createPublishedQuiz(2L, 15L, null);

        getAs("/api/v1/courses/{courseId}/assessments", LEARNER, UserRole.LEARNER, COURSE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(quizId));

        ResultActions first = start(quizId, LEARNER).andExpect(status().isCreated());
        submit(readLong(first, "$.attemptId"), LEARNER, answersByText(first, "String", "True"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(33))
                .andExpect(jsonPath("$.passed").value(false));

        ResultActions second = start(quizId, LEARNER).andExpect(status().isCreated());
        submit(readLong(second, "$.attemptId"), LEARNER, answersByText(second, "int", "True"))
                .andExpect(jsonPath("$.score").value(100))
                .andExpect(jsonPath("$.passed").value(true));

        start(quizId, LEARNER).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MAX_ATTEMPTS_REACHED"));
        getAs("/api/v1/assessments/{id}/attempts/me", LEARNER, UserRole.LEARNER, quizId)
                .andExpect(jsonPath("$.length()").value(2));
        getAs("/api/v1/assessments/{id}/attempts", TRAINER, UserRole.TRAINER, quizId)
                .andExpect(jsonPath("$.totalElements").value(2));

        // Stored as the migrations define them (status, attempt numbers, points).
        assertThat(jdbc.queryForList("SELECT attempt_number FROM monolith.attempt WHERE assessment_id = ? "
                + "AND status = 'SUBMITTED' ORDER BY attempt_number", Long.class, quizId)).containsExactly(1L, 2L);
    }

    @Test
    void anExpiredAttemptIsCommittedAsExpiredOnPostgres() throws Exception {
        long quizId = createPublishedQuiz(2L, 5L, null);
        ResultActions started = start(quizId, LEARNER);
        long attemptId = readLong(started, "$.attemptId");

        CLOCK.advance(Duration.ofMinutes(6));
        submit(attemptId, LEARNER, answersByText(started, "int", "True"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ATTEMPT_TIME_EXPIRED"));

        assertThat(jdbc.queryForObject("SELECT status FROM monolith.attempt WHERE attempt_id = ?", String.class,
                attemptId)).isEqualTo("EXPIRED");
    }

    @Test
    void securityAndSoftDeleteWorkOnPostgres() throws Exception {
        long quizId = createPublishedQuiz(1L, null, null);

        start(quizId, NOT_ENROLLED).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_ENROLLED"));
        start(quizId, DROPPED).andExpect(status().isForbidden());
        getAs("/api/v1/assessments/{id}", OTHER_TRAINER, UserRole.TRAINER, quizId).andExpect(status().isForbidden());

        deleteAs("/api/v1/assessments/{id}", TRAINER, UserRole.TRAINER, quizId).andExpect(status().isNoContent());
        getAs("/api/v1/assessments/{id}", LEARNER, UserRole.LEARNER, quizId).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT is_active FROM monolith.assessment WHERE assessment_id = ?",
                Boolean.class, quizId)).isFalse();
    }
}
