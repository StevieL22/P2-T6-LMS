package com.revature.lms.notification;

import com.revature.lms.notification.NotificationDtos.AtRiskLearner;
import com.revature.lms.notification.NotificationDtos.AuditEntry;
import com.revature.lms.notification.NotificationDtos.Audience;
import com.revature.lms.notification.NotificationDtos.CourseReport;
import com.revature.lms.notification.NotificationDtos.LearnerReport;
import com.revature.lms.notification.NotificationDtos.ReportSummaryResponse;
import com.revature.lms.notification.NotificationDtos.UsersByRole;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Report and audit SQL queries
@Service
public class ReportService {

    private final JdbcTemplate jdbcTemplate;
    // Title sent by Notify
    public static final String NOTIFY_TITLE = "Your quiz needs attention";
    public ReportService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }
    public ReportSummaryResponse getSummary() {
        long totalEnrolments = count("SELECT COUNT(*) FROM monolith.enrollment");
        long completedEnrolments = count("SELECT COUNT(*) FROM monolith.enrollment WHERE status = 'COMPLETED'");
        long attempts = count("SELECT COUNT(*) FROM monolith.attempt WHERE score IS NOT NULL");
        long passedAttempts = count("""
                SELECT COUNT(*) FROM monolith.attempt a
                JOIN monolith.assessment s ON s.assessment_id = a.assessment_id
                WHERE a.score >= s.passing_score
                """);

        return new ReportSummaryResponse(
                count("SELECT COUNT(*) FROM monolith.\"user\" WHERE is_active = true"),
                usersByRole(),
                count("SELECT COUNT(*) FROM monolith.course WHERE COALESCE(is_active, status <> 'ARCHIVED')"),
                count("""
                        SELECT COUNT(*) FROM monolith.course
                        WHERE COALESCE(is_active, status <> 'ARCHIVED')
                          AND status IN ('AVAILABLE', 'PUBLISHED')
                        """),
                totalEnrolments,
                count("SELECT COUNT(*) FROM monolith.enrollment WHERE status = 'ACTIVE'"),
                completedEnrolments,
                percent(completedEnrolments, totalEnrolments),
                attempts,
                percent(passedAttempts, attempts),
                Instant.now()
        );
    }

    // Counts active users per role
    private UsersByRole usersByRole() {
        Map<String, Long> counts = new HashMap<>();
        for (Map<String, Object> row : jdbcTemplate.queryForList("""
                SELECT r.name AS role_name, COUNT(DISTINCT ur.user_id) AS user_count
                FROM monolith.user_role ur
                JOIN monolith.app_role r ON r.role_id = ur.role_id
                JOIN monolith."user" u ON u.user_id = ur.user_id
                WHERE u.is_active = true
                GROUP BY r.name
                """)) {
            counts.put((String) row.get("role_name"), ((Number) row.get("user_count")).longValue());
        }
        return new UsersByRole(
                counts.getOrDefault("ADMIN", 0L),
                counts.getOrDefault("TRAINER", 0L),
                counts.getOrDefault("LEARNER", 0L)
        );
    }
    // Latest attempt below passing score
    public List<AtRiskLearner> getAtRiskLearners() {
        return jdbcTemplate.queryForList("""
                SELECT u.user_id, u.first_name, u.last_name, s.assessment_id, s.title,
                       a.score, s.passing_score, s.max_attempts,
                       (SELECT COUNT(*) FROM monolith.attempt x
                        WHERE x.user_id = a.user_id AND x.assessment_id = a.assessment_id
                        AND x.score IS NOT NULL) AS attempts_used,
                       (SELECT MAX(n.created_at) FROM monolith.notification n
                        WHERE n.recipient_id = a.user_id AND n.title = ?
                        AND n.message LIKE ('%on ' || s.title || '.%')
                        AND (a.submitted_at IS NULL OR n.created_at >= a.submitted_at)) AS notified_at
                FROM monolith.attempt a
                JOIN monolith.assessment s ON s.assessment_id = a.assessment_id
                JOIN monolith."user" u ON u.user_id = a.user_id
                WHERE a.score IS NOT NULL AND a.score < s.passing_score AND u.is_active = true
                AND a.attempt_id = (SELECT MAX(y.attempt_id) FROM monolith.attempt y
                                    WHERE y.user_id = a.user_id AND y.assessment_id = a.assessment_id
                                    AND y.score IS NOT NULL)
                ORDER BY a.score, u.last_name
                LIMIT 20
                """, NOTIFY_TITLE).stream().map(row -> {
            long used = number(row, "attempts_used");
            long max = number(row, "max_attempts");
            return new AtRiskLearner(number(row, "user_id"), (String) row.get("first_name"),
                    (String) row.get("last_name"), number(row, "assessment_id"), (String) row.get("title"),
                    number(row, "score"), number(row, "passing_score"), used, max, Math.max(0, max - used), instant(row.get("notified_at")));
        }).toList();
    }
    // Enrolment and scores per course
    public List<CourseReport> getCourseReports() {
        return jdbcTemplate.queryForList("""
                SELECT c.course_id, c.name, c.status, t.first_name, t.last_name,
                       (SELECT COUNT(*) FROM monolith.enrollment e WHERE e.course_id = c.course_id) AS enrolments,
                       (SELECT COUNT(*) FROM monolith.enrollment e
                        WHERE e.course_id = c.course_id AND e.status = 'COMPLETED') AS completed,
                       (SELECT COUNT(*) FROM monolith.attempt a JOIN monolith.assessment s ON s.assessment_id = a.assessment_id
                        WHERE s.course_id = c.course_id AND a.score IS NOT NULL) AS attempts,
                       (SELECT COUNT(*) FROM monolith.attempt a JOIN monolith.assessment s ON s.assessment_id = a.assessment_id
                        WHERE s.course_id = c.course_id AND a.score >= s.passing_score) AS passed,
                       (SELECT COALESCE(SUM(a.score), 0) FROM monolith.attempt a JOIN monolith.assessment s
                        ON s.assessment_id = a.assessment_id WHERE s.course_id = c.course_id) AS score_sum
                FROM monolith.course c
                LEFT JOIN monolith."user" t ON t.user_id = c.trainer_id
                WHERE COALESCE(c.is_active, c.status <> 'ARCHIVED')
                ORDER BY c.name, c.course_id
                """).stream().map(row -> {
            long enrolments = number(row, "enrolments");
            long completed = number(row, "completed");
            long attempts = number(row, "attempts");
            return new CourseReport(number(row, "course_id"), (String) row.get("name"), (String) row.get("status"),
                    row.get("first_name") == null ? "Unassigned" : row.get("first_name") + " " + row.get("last_name"), enrolments, completed,
                    percent(completed, enrolments), attempts, average(number(row, "score_sum"), attempts),
                    percent(number(row, "passed"), attempts));
        }).toList();
    }
    // Enrolment and scores per learner
    public List<LearnerReport> getLearnerReports() {
        return jdbcTemplate.queryForList("""
                SELECT u.user_id, u.first_name, u.last_name, u.email,
                       (SELECT COUNT(*) FROM monolith.enrollment e WHERE e.user_id = u.user_id) AS enrolments,
                       (SELECT COUNT(*) FROM monolith.enrollment e
                        WHERE e.user_id = u.user_id AND e.status = 'COMPLETED') AS completed,
                       (SELECT COUNT(*) FROM monolith.attempt a WHERE a.user_id = u.user_id AND a.score IS NOT NULL) AS attempts,
                       (SELECT COUNT(*) FROM monolith.attempt a JOIN monolith.assessment s ON s.assessment_id = a.assessment_id
                        WHERE a.user_id = u.user_id AND a.score >= s.passing_score) AS passed,
                       (SELECT COALESCE(SUM(a.score), 0) FROM monolith.attempt a WHERE a.user_id = u.user_id) AS score_sum
                FROM monolith."user" u
                WHERE u.is_active = true AND EXISTS (
                    SELECT 1 FROM monolith.user_role ur JOIN monolith.app_role r ON r.role_id = ur.role_id
                    WHERE ur.user_id = u.user_id AND r.name = 'LEARNER')
                ORDER BY u.last_name, u.first_name, u.user_id
                """).stream().map(row -> {
            long attempts = number(row, "attempts");
            return new LearnerReport(number(row, "user_id"), (String) row.get("first_name"),
                    (String) row.get("last_name"), (String) row.get("email"), number(row, "enrolments"),
                    number(row, "completed"), attempts, average(number(row, "score_sum"), attempts),
                    percent(number(row, "passed"), attempts));
        }).toList();
    }
    // Active users matching the request
    public List<Long> findRecipients(Audience audience, List<Long> userIds) {
        if (userIds != null && !userIds.isEmpty()) {
            Set<Long> wanted = new HashSet<>(userIds);
            return jdbcTemplate.queryForList("SELECT user_id FROM monolith.\"user\" WHERE is_active = true ORDER BY user_id", Long.class)
                    .stream().filter(wanted::contains).toList();
        }
        if (audience == Audience.ALL) {
            return jdbcTemplate.queryForList("SELECT user_id FROM monolith.\"user\" WHERE is_active = true ORDER BY user_id", Long.class);
        }
        return jdbcTemplate.queryForList("""
                SELECT DISTINCT u.user_id FROM monolith."user" u
                JOIN monolith.user_role ur ON ur.user_id = u.user_id
                JOIN monolith.app_role r ON r.role_id = ur.role_id
                WHERE u.is_active = true AND r.name = ?
                ORDER BY u.user_id
                """, Long.class, audience.name());
    }
    // Full name for audit details
    public String findUserName(Long userId) {
        return jdbcTemplate.query("SELECT first_name, last_name FROM monolith.\"user\" WHERE user_id = ?",
                (rs, rowNum) -> rs.getString("first_name") + " " + rs.getString("last_name"), userId)
                .stream().findFirst().orElse("user " + userId);
    }
    // Saves one admin action
    public void recordAudit(Long adminId, String action, String detail) {
        jdbcTemplate.update("INSERT INTO monolith.admin_audit (created_at, admin_id, action, detail) VALUES (?, ?, ?, ?)",
                Timestamp.from(Instant.now()), adminId, action, detail.length() > 500 ? detail.substring(0, 500) : detail);
    }
    // Newest admin actions first
    public List<AuditEntry> getAuditLog(int limit) {
        return jdbcTemplate.query("""
                SELECT a.audit_id, a.admin_id, u.first_name, u.last_name, a.action, a.detail, a.created_at
                FROM monolith.admin_audit a
                LEFT JOIN monolith."user" u ON u.user_id = a.admin_id
                ORDER BY a.created_at DESC, a.audit_id DESC
                LIMIT ?
                """, (rs, rowNum) -> new AuditEntry(rs.getLong("audit_id"), rs.getLong("admin_id"),
                rs.getString("first_name") == null ? "Unknown" : rs.getString("first_name") + " " + rs.getString("last_name"),
                rs.getString("action"), rs.getString("detail"), rs.getTimestamp("created_at").toInstant()), limit);
    }
    // Timestamp types differ per driver
    private static Instant instant(Object value) {
        if (value instanceof Timestamp timestamp) {
            return timestamp.toInstant();
        }
        if (value instanceof OffsetDateTime offset) {
            return offset.toInstant();
        }
        return null;
    }
    private static long number(Map<String, Object> row, String column) {
        return ((Number) row.get(column)).longValue();
    }
    private long count(String sql) {
        Long result = jdbcTemplate.queryForObject(sql, Long.class);
        return result == null ? 0 : result;
    }
    // Mean score to one decimal
    static double average(long sum, long count) {
        return count == 0 ? 0 : Math.round(sum * 10.0 / count) / 10.0;
    }
    // Percent to one decimal place
    static double percent(long part, long total) {
        return total == 0 ? 0 : Math.round(part * 1000.0 / total) / 10.0;
    }
}
