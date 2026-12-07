package com.revature.lms.review.repository;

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
 * Runs the REAL Flyway migrations (V1, V2, V6_x, V7, V8, V8_1, V8_2) on PostgreSQL and checks the
 * review table rules that H2 (create-drop) cannot prove.
 * Skipped unless POSTGRES_PASSWORD is set. Uses its own database lms_m5_reviews_test, which it
 * creates and cleans - never lms / lms_dev.
 * Optional: POSTGRES_HOST (localhost), POSTGRES_PORT (5432), POSTGRES_USER (postgres).
 */
class ReviewSchemaPostgresTest {

    static final String DATABASE = "lms_m5_reviews_test";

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
            s.execute("DELETE FROM monolith.review");
            s.execute("DELETE FROM monolith.enrollment");
            s.execute("DELETE FROM monolith.course");
            s.execute("DELETE FROM monolith.user_role");
            s.execute("DELETE FROM monolith.\"user\"");
            s.execute("INSERT INTO monolith.\"user\" (user_id, email, password_hash, first_name, last_name) VALUES "
                    + "(5, 'trainer@lms.test', 'x', 'Tara', 'Trainer'), (7, 'learner@lms.test', 'x', 'Leo', 'Learner')");
            s.execute("INSERT INTO monolith.course (course_id, trainer_id, name, status, is_active) "
                    + "VALUES (1, 5, 'Java Fundamentals', 'AVAILABLE', true), (2, 5, 'Spring Boot APIs', 'AVAILABLE', true)");
            s.execute("INSERT INTO monolith.enrollment (enrollment_id, user_id, course_id, status, completed_at) "
                    + "VALUES (11, 7, 1, 'COMPLETED', now()), (12, 7, 2, 'ACTIVE', null)");
        }
    }

    @Test
    void reviewIdIsGeneratedAndDefaultsAreFilled() throws SQLException {
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO monolith.review (enrollment_id, course_id, user_id, rating, comment) "
                        + "VALUES (11, 1, 7, 5, 'Great course for beginners') "
                        + "RETURNING review_id, status, is_active, created_at, updated_at, rejection_reason")) {
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getLong("review_id")).isPositive();
                assertThat(rs.getString("status")).isEqualTo("PENDING");
                assertThat(rs.getBoolean("is_active")).isTrue();
                assertThat(rs.getObject("created_at")).isNotNull();
                assertThat(rs.getObject("updated_at")).isNotNull();
                assertThat(rs.getString("rejection_reason")).isNull();
            }
        }
    }

    @Test
    void ratingMustBeBetweenOneAndFive() {
        assertThatThrownBy(() -> insert("INSERT INTO monolith.review (enrollment_id, course_id, user_id, rating) VALUES (11, 1, 7, 6)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("ck_review_rating");
        assertThatThrownBy(() -> insert("INSERT INTO monolith.review (enrollment_id, course_id, user_id, rating) VALUES (11, 1, 7, 0)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("ck_review_rating");
    }

    @Test
    void requiredColumnsCannotBeNull() {
        assertThatThrownBy(() -> insert("INSERT INTO monolith.review (course_id, user_id, rating) VALUES (1, 7, 4)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("enrollment_id");
        assertThatThrownBy(() -> insert("INSERT INTO monolith.review (enrollment_id, user_id, rating) VALUES (11, 7, 4)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("course_id");
        assertThatThrownBy(() -> insert("INSERT INTO monolith.review (enrollment_id, course_id, rating) VALUES (11, 1, 4)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("user_id");
        assertThatThrownBy(() -> insert("INSERT INTO monolith.review (enrollment_id, course_id, user_id) VALUES (11, 1, 7)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("rating");
    }

    @Test
    void oneReviewPerEnrolment() throws SQLException {
        insert("INSERT INTO monolith.review (enrollment_id, course_id, user_id, rating) VALUES (11, 1, 7, 4)");

        assertThatThrownBy(() -> insert("INSERT INTO monolith.review (enrollment_id, course_id, user_id, rating) VALUES (11, 1, 7, 2)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("uq_enrollment_id");
    }

    @Test
    void courseAndUserMustExist() {
        assertThatThrownBy(() -> insert("INSERT INTO monolith.review (enrollment_id, course_id, user_id, rating) VALUES (11, 99, 7, 4)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("fk_review_course");
        assertThatThrownBy(() -> insert("INSERT INTO monolith.review (enrollment_id, course_id, user_id, rating) VALUES (11, 1, 99, 4)"))
                .isInstanceOf(SQLException.class).hasMessageContaining("fk_review_user");
    }

    @Test
    void rejectedReviewNeedsAReasonAndStatusIsChecked() {
        assertThatThrownBy(() -> insert("INSERT INTO monolith.review (enrollment_id, course_id, user_id, rating, status) "
                + "VALUES (11, 1, 7, 4, 'REJECTED')"))
                .isInstanceOf(SQLException.class).hasMessageContaining("ck_review_rejection_reason");
        assertThatThrownBy(() -> insert("INSERT INTO monolith.review (enrollment_id, course_id, user_id, rating, status) "
                + "VALUES (11, 1, 7, 4, 'HIDDEN')"))
                .isInstanceOf(SQLException.class).hasMessageContaining("review_status_check");
    }

    @Test
    void commentAndReasonLengthsAreLimited() {
        String longComment = "x".repeat(1001);
        assertThatThrownBy(() -> insert("INSERT INTO monolith.review (enrollment_id, course_id, user_id, rating, comment) "
                + "VALUES (11, 1, 7, 4, '" + longComment + "')"))
                .isInstanceOf(SQLException.class).hasMessageContaining("ck_review_comment_length");
        String longReason = "x".repeat(501);
        assertThatThrownBy(() -> insert("INSERT INTO monolith.review (enrollment_id, course_id, user_id, rating, status, rejection_reason) "
                + "VALUES (11, 1, 7, 4, 'REJECTED', '" + longReason + "')"))
                .isInstanceOf(SQLException.class);
    }

    private static void insert(String sql) throws SQLException {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.executeUpdate(sql);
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
