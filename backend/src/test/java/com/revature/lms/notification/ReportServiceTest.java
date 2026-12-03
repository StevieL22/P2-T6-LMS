package com.revature.lms.notification;

import com.revature.lms.notification.NotificationDtos.ReportSummaryResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.*;

// Runs the real SQL on its own H2 database, so other modules' entities never get in the way
class ReportServiceTest {

    private JdbcTemplate jdbc;
    private ReportService reportService;

    // Fresh minimal copies of the V1 tables M6 reads, before every test
    @BeforeEach
    void createTables() {
        jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:lms-report-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", ""));
        reportService = new ReportService(jdbc);
        jdbc.execute("DROP ALL OBJECTS");
        jdbc.execute("CREATE SCHEMA monolith");
        jdbc.execute("CREATE TABLE monolith.\"user\" (user_id BIGINT PRIMARY KEY, is_active BOOLEAN NOT NULL)");
        jdbc.execute("CREATE TABLE monolith.app_role (role_id BIGINT PRIMARY KEY, name VARCHAR(100) NOT NULL)");
        jdbc.execute("CREATE TABLE monolith.user_role (user_role_id BIGINT PRIMARY KEY, user_id BIGINT NOT NULL, role_id BIGINT NOT NULL)");
        jdbc.execute("CREATE TABLE monolith.course (course_id BIGINT PRIMARY KEY, status VARCHAR NOT NULL, is_active BOOLEAN NOT NULL)");
        jdbc.execute("CREATE TABLE monolith.enrollment (enrollment_id BIGINT PRIMARY KEY, status VARCHAR NOT NULL)");
        jdbc.execute("CREATE TABLE monolith.assessment (assessment_id BIGINT PRIMARY KEY, passing_score BIGINT NOT NULL)");
        jdbc.execute("CREATE TABLE monolith.attempt (attempt_id BIGINT PRIMARY KEY, assessment_id BIGINT NOT NULL, score BIGINT)");
    }

    @Test
    void emptyDatabaseGivesZeros() {
        ReportSummaryResponse summary = reportService.getSummary();

        assertEquals(0, summary.totalUsers());
        assertEquals(0, summary.usersByRole().learner());
        assertEquals(0.0, summary.completionRatePercent());
        assertEquals(0.0, summary.passRatePercent());
        assertNotNull(summary.generatedAt());
    }

    @Test
    void countsEveryFigure() {
        jdbc.update("INSERT INTO monolith.\"user\" VALUES (1, true), (2, true), (3, true), (4, false)");
        jdbc.update("INSERT INTO monolith.app_role VALUES (1, 'ADMIN'), (2, 'TRAINER'), (3, 'LEARNER')");
        jdbc.update("INSERT INTO monolith.user_role VALUES (1, 1, 1), (2, 2, 2), (3, 3, 3), (4, 4, 3)");
        jdbc.update("INSERT INTO monolith.course VALUES (1, 'PUBLISHED', true), (2, 'DRAFT', true), (3, 'PUBLISHED', false)");
        jdbc.update("INSERT INTO monolith.enrollment VALUES (1, 'ACTIVE'), (2, 'COMPLETED'), (3, 'CANCELLED')");
        jdbc.update("INSERT INTO monolith.assessment VALUES (1, 70)");
        jdbc.update("INSERT INTO monolith.attempt VALUES (1, 1, 90), (2, 1, 50), (3, 1, 70), (4, 1, NULL)");

        ReportSummaryResponse summary = reportService.getSummary();

        assertEquals(3, summary.totalUsers());
        assertEquals(1, summary.usersByRole().admin());
        assertEquals(1, summary.usersByRole().trainer());
        assertEquals(1, summary.usersByRole().learner());
        assertEquals(2, summary.totalCourses());
        assertEquals(1, summary.publishedCourses());
        assertEquals(3, summary.totalEnrolments());
        assertEquals(1, summary.activeEnrolments());
        assertEquals(1, summary.completedEnrolments());
        assertEquals(33.3, summary.completionRatePercent());
        assertEquals(3, summary.assessmentAttempts());
        assertEquals(66.7, summary.passRatePercent());
    }

    @Test
    void percentRoundsToOneDecimal() {
        assertEquals(0.0, ReportService.percent(5, 0));
        assertEquals(32.6, ReportService.percent(31, 95));
        assertEquals(100.0, ReportService.percent(4, 4));
    }
}
