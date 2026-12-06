package com.revature.lms.review.trainerfeedback.repository;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Runs ALL real Flyway migrations (V1 ... V5_2 ... V6_x) on PostgreSQL and checks the V5_2 rules that H2
 * (create-drop) cannot prove: one OPEN request per course (partial unique index), one answer per learner,
 * ratings 1-5, status values, close date after open date, foreign keys, length limits.
 * Skipped unless POSTGRES_PASSWORD is set. Own database lms_m5_tf_test - never lms / lms_dev.
 */
class TrainerFeedbackSchemaPostgresTest {

    static final String DATABASE = "lms_m5_tf_test";

    private static String password;
    private static String user;
    private static String server;

    @BeforeAll
    static void migrate() throws SQLException {
        password = System.getenv("POSTGRES_PASSWORD");
        assumeTrue(password != null && !password.isBlank(), "POSTGRES_PASSWORD not set - Postgres test skipped");
        user = env("POSTGRES_USER", "postgres");
        server = "jdbc:postgresql://" + env("POSTGRES_HOST", "localhost") + ":" + env("POSTGRES_PORT", "5432") + "/";
        createDatabaseIfMissing();
        Flyway flyway = Flyway.configure()
                .dataSource(server + DATABASE, user, password)
                .schemas("monolith")
                .defaultSchema("monolith")
                .locations("classpath:db/migration")
                .cleanDisabled(false)
                .load();
        flyway.clean();
        flyway.migrate();
    }

    @BeforeEach
    void seed() throws SQLException {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.execute("DELETE FROM monolith.trainer_feedback_response");
            s.execute("DELETE FROM monolith.trainer_feedback_request");
            s.execute("DELETE FROM monolith.enrollment");
            s.execute("DELETE FROM monolith.course");
            s.execute("DELETE FROM monolith.user_role");
            s.execute("DELETE FROM monolith.\"user\"");
            s.execute("INSERT INTO monolith.\"user\" (user_id, email, password_hash, first_name, last_name) VALUES "
                    + "(5, 'trainer@lms.test', 'x', 'Tara', 'Trainer'), (7, 'learner@lms.test', 'x', 'Leo', 'Learner'), "
                    + "(8, 'other@lms.test', 'x', 'Olga', 'Other')");
            s.execute("INSERT INTO monolith.course (course_id, trainer_id, name, status, is_active) "
                    + "VALUES (1, 5, 'Java Fundamentals', 'AVAILABLE', true), (2, 5, 'Spring Boot APIs', 'AVAILABLE', true)");
        }
    }

    @Test
    void requestIdIsGeneratedAndDefaultsAreFilled() throws SQLException {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.executeUpdate("INSERT INTO monolith.trainer_feedback_request (course_id, trainer_id) VALUES (1, 5)");
            try (ResultSet rs = s.executeQuery("SELECT request_id, status, opens_at, created_at, updated_at, closes_at "
                    + "FROM monolith.trainer_feedback_request")) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getLong("request_id")).isPositive();
                assertThat(rs.getString("status")).isEqualTo("OPEN");
                assertThat(rs.getTimestamp("opens_at")).isNotNull();
                assertThat(rs.getTimestamp("created_at")).isNotNull();
                assertThat(rs.getTimestamp("updated_at")).isNotNull();
                assertThat(rs.getTimestamp("closes_at")).isNull();
            }
        }
    }

    @Test
    void onlyOneOpenRequestPerCourseButClosedOnesMayPileUp() throws SQLException {
        insert("INSERT INTO monolith.trainer_feedback_request (course_id, trainer_id, status) VALUES (1, 5, 'CLOSED')");
        insert("INSERT INTO monolith.trainer_feedback_request (course_id, trainer_id, status) VALUES (1, 5, 'CLOSED')");
        insert("INSERT INTO monolith.trainer_feedback_request (course_id, trainer_id, status) VALUES (1, 5, 'OPEN')");
        insert("INSERT INTO monolith.trainer_feedback_request (course_id, trainer_id, status) VALUES (2, 5, 'OPEN')");

        assertThatThrownBy(() -> insert("INSERT INTO monolith.trainer_feedback_request (course_id, trainer_id, status) VALUES (1, 5, 'OPEN')"))
                .isInstanceOf(SQLException.class).hasMessageContaining("uq_tf_request_one_open_per_course");
    }

    @Test
    void statusCloseDateMessageAndForeignKeysAreChecked() {
        assertThatThrownBy(() -> insert("INSERT INTO monolith.trainer_feedback_request (course_id, trainer_id, status) VALUES (1, 5, 'PAUSED')"))
                .isInstanceOf(SQLException.class).hasMessageContaining("ck_tf_request_status");
        assertThatThrownBy(() -> insert("INSERT INTO monolith.trainer_feedback_request (course_id, trainer_id, opens_at, closes_at) "
                + "VALUES (1, 5, '2026-12-04T12:00:00Z', '2026-12-01T12:00:00Z')"))
                .isInstanceOf(SQLException.class).hasMessageContaining("ck_tf_request_closes_after_opens");
        assertThatThrownBy(() -> insert("INSERT INTO monolith.trainer_feedback_request (course_id, trainer_id, message) "
                + "VALUES (1, 5, '" + "x".repeat(501) + "')"))
                .isInstanceOf(SQLException.class);
        assertThatThrownBy(() -> insert("INSERT INTO monolith.trainer_feedback_request (course_id, trainer_id) VALUES (99, 5)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("fk_tf_request_course");
        assertThatThrownBy(() -> insert("INSERT INTO monolith.trainer_feedback_request (course_id, trainer_id) VALUES (1, 99)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("fk_tf_request_trainer");
    }

    @Test
    void aLearnerAnswersOnceWithRatingsFromOneToFive() throws SQLException {
        long requestId = openRequest();
        insert("INSERT INTO monolith.trainer_feedback_response (request_id, learner_id, overall_rating) VALUES (" + requestId + ", 7, 5)");
        insert("INSERT INTO monolith.trainer_feedback_response (request_id, learner_id, overall_rating, clarity_rating, pace_rating, "
                + "helpfulness_rating, engagement_rating, comment) VALUES (" + requestId + ", 8, 1, 1, 5, 3, 2, 'ok')");

        assertThatThrownBy(() -> insert("INSERT INTO monolith.trainer_feedback_response (request_id, learner_id, overall_rating) "
                + "VALUES (" + requestId + ", 7, 4)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("uq_tf_response_request_learner");
        for (String column : new String[]{"overall_rating", "clarity_rating", "pace_rating", "helpfulness_rating", "engagement_rating"}) {
            String overall = column.equals("overall_rating") ? "" : "overall_rating, ";
            String overallValue = column.equals("overall_rating") ? "" : "3, ";
            assertThatThrownBy(() -> insert("DELETE FROM monolith.trainer_feedback_response WHERE learner_id = 8; "
                    + "INSERT INTO monolith.trainer_feedback_response (request_id, learner_id, " + overall + column + ") "
                    + "VALUES (" + requestId + ", 8, " + overallValue + "6)"))
                    .as(column).isInstanceOf(SQLException.class).hasMessageContaining("ck_tf_response_ratings");
        }
    }

    @Test
    void overallIsRequiredCommentIsLimitedAndRequestAndLearnerMustExist() throws SQLException {
        long requestId = openRequest();
        assertThatThrownBy(() -> insert("INSERT INTO monolith.trainer_feedback_response (request_id, learner_id) VALUES (" + requestId + ", 7)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("overall_rating");
        assertThatThrownBy(() -> insert("INSERT INTO monolith.trainer_feedback_response (request_id, learner_id, overall_rating, comment) "
                + "VALUES (" + requestId + ", 7, 4, '" + "x".repeat(1001) + "')"))
                .isInstanceOf(SQLException.class);
        assertThatThrownBy(() -> insert("INSERT INTO monolith.trainer_feedback_response (request_id, learner_id, overall_rating) VALUES (999999, 7, 4)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("fk_tf_response_request");
        assertThatThrownBy(() -> insert("INSERT INTO monolith.trainer_feedback_response (request_id, learner_id, overall_rating) "
                + "VALUES (" + requestId + ", 99, 4)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("fk_tf_response_learner");
    }

    private static long openRequest() throws SQLException {
        try (Connection c = connect(); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("INSERT INTO monolith.trainer_feedback_request (course_id, trainer_id) VALUES (1, 5) RETURNING request_id")) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static void insert(String sql) throws SQLException {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(server + DATABASE, user, password);
    }

    private static void createDatabaseIfMissing() throws SQLException {
        try (Connection c = DriverManager.getConnection(server + "postgres", user, password);
             PreparedStatement ps = c.prepareStatement("SELECT 1 FROM pg_database WHERE datname = ?")) {
            ps.setString(1, DATABASE);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    try (Statement s = c.createStatement()) {
                        s.execute("CREATE DATABASE " + DATABASE);
                    }
                }
            }
        }
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
