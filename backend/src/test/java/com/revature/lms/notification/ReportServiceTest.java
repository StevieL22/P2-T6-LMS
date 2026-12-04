package com.revature.lms.notification;

import com.revature.lms.notification.NotificationDtos.AtRiskLearner;
import com.revature.lms.notification.NotificationDtos.Audience;
import com.revature.lms.notification.NotificationDtos.ReportSummaryResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// Real SQL on separate H2 database
class ReportServiceTest {

    private JdbcTemplate jdbc;
    private ReportService reportService;
    // Fresh tables before every test
    @BeforeEach
    void createTables() {
        jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:lms-report-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", ""));
        reportService = new ReportService(jdbc);
        jdbc.execute("DROP ALL OBJECTS");
        jdbc.execute("CREATE SCHEMA monolith");
        jdbc.execute("CREATE TABLE monolith.\"user\" (user_id BIGINT PRIMARY KEY, is_active BOOLEAN NOT NULL, first_name VARCHAR DEFAULT 'Test', last_name VARCHAR DEFAULT 'User')");
        jdbc.execute("CREATE TABLE monolith.app_role (role_id BIGINT PRIMARY KEY, name VARCHAR(100) NOT NULL)");
        jdbc.execute("CREATE TABLE monolith.user_role (user_role_id BIGINT PRIMARY KEY, user_id BIGINT NOT NULL, role_id BIGINT NOT NULL)");
        jdbc.execute("CREATE TABLE monolith.course (course_id BIGINT PRIMARY KEY, status VARCHAR NOT NULL, is_active BOOLEAN NOT NULL)");
        jdbc.execute("CREATE TABLE monolith.enrollment (enrollment_id BIGINT PRIMARY KEY, status VARCHAR NOT NULL)");
        jdbc.execute("CREATE TABLE monolith.assessment (assessment_id BIGINT PRIMARY KEY, passing_score BIGINT NOT NULL, title VARCHAR DEFAULT 'Quiz', max_attempts BIGINT DEFAULT 3)");
        jdbc.execute("CREATE TABLE monolith.attempt (attempt_id BIGINT PRIMARY KEY, assessment_id BIGINT NOT NULL, score BIGINT, user_id BIGINT DEFAULT 3)");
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
        jdbc.update("INSERT INTO monolith.\"user\" (user_id, is_active) VALUES (1, true), (2, true), (3, true), (4, false)");
        jdbc.update("INSERT INTO monolith.app_role VALUES (1, 'ADMIN'), (2, 'TRAINER'), (3, 'LEARNER')");
        jdbc.update("INSERT INTO monolith.user_role VALUES (1, 1, 1), (2, 2, 2), (3, 3, 3), (4, 4, 3)");
        jdbc.update("INSERT INTO monolith.course VALUES (1, 'PUBLISHED', true), (2, 'DRAFT', true), (3, 'PUBLISHED', false)");
        jdbc.update("INSERT INTO monolith.enrollment VALUES (1, 'ACTIVE'), (2, 'COMPLETED'), (3, 'CANCELLED')");
        jdbc.update("INSERT INTO monolith.assessment (assessment_id, passing_score) VALUES (1, 70)");
        jdbc.update("INSERT INTO monolith.attempt (attempt_id, assessment_id, score) VALUES (1, 1, 90), (2, 1, 50), (3, 1, 70), (4, 1, NULL)");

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
    void findsLearnersWhoseLatestAttemptFailed() {
        jdbc.update("INSERT INTO monolith.\"user\" VALUES (3, true, 'Ada', 'Lovelace'), (5, true, 'Ben', 'Ng'), (6, false, 'Cy', 'Old')");
        jdbc.update("INSERT INTO monolith.assessment VALUES (1, 70, 'SQL Final', 3), (2, 60, 'Java Quiz', 2)");
        jdbc.update("""
                INSERT INTO monolith.attempt VALUES
                (10, 1, 50, 3), (11, 1, 65, 3), (12, 1, 40, 5), (13, 1, 80, 5),
                (14, 2, 30, 5), (15, 2, 10, 6), (16, 2, NULL, 3)
                """);

        List<AtRiskLearner> atRisk = reportService.getAtRiskLearners();

        assertEquals(2, atRisk.size());
        assertEquals(new AtRiskLearner(5L, "Ben", "Ng", 2L, "Java Quiz", 30, 60, 1, 2, 1), atRisk.get(0));
        assertEquals(new AtRiskLearner(3L, "Ada", "Lovelace", 1L, "SQL Final", 65, 70, 2, 3, 1), atRisk.get(1));
    }

    @Test
    void findsActiveRecipientsByRoleOrId() {
        jdbc.update("INSERT INTO monolith.\"user\" (user_id, is_active) VALUES (1, true), (3, true), (5, true), (6, false)");
        jdbc.update("INSERT INTO monolith.app_role VALUES (1, 'ADMIN'), (3, 'LEARNER')");
        jdbc.update("INSERT INTO monolith.user_role VALUES (1, 1, 1), (2, 3, 3), (3, 5, 3), (4, 6, 3)");

        assertEquals(List.of(3L, 5L), reportService.findRecipients(Audience.LEARNER, null));
        assertEquals(List.of(1L, 3L, 5L), reportService.findRecipients(Audience.ALL, null));
        assertEquals(List.of(5L), reportService.findRecipients(null, List.of(5L, 6L, 99L)));
    }

    @Test
    void percentRoundsToOneDecimal() {
        assertEquals(0.0, ReportService.percent(5, 0));
        assertEquals(32.6, ReportService.percent(31, 95));
        assertEquals(100.0, ReportService.percent(4, 4));
    }
}
