package com.revature.lms.notification;

import com.revature.lms.notification.NotificationDtos.AtRiskLearner;
import com.revature.lms.notification.NotificationDtos.Audience;
import com.revature.lms.notification.NotificationDtos.ReportSummaryResponse;
import com.revature.lms.notification.NotificationDtos.UsersByRole;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Read only queries using SQL
@Service
public class ReportService {

    private final JdbcTemplate jdbcTemplate;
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
                count("SELECT COUNT(*) FROM monolith.course WHERE is_active = true"),
                count("SELECT COUNT(*) FROM monolith.course WHERE is_active = true AND status = 'PUBLISHED'"),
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
                        AND x.score IS NOT NULL) AS attempts_used
                FROM monolith.attempt a
                JOIN monolith.assessment s ON s.assessment_id = a.assessment_id
                JOIN monolith."user" u ON u.user_id = a.user_id
                WHERE a.score IS NOT NULL AND a.score < s.passing_score AND u.is_active = true
                AND a.attempt_id = (SELECT MAX(y.attempt_id) FROM monolith.attempt y
                                    WHERE y.user_id = a.user_id AND y.assessment_id = a.assessment_id
                                    AND y.score IS NOT NULL)
                ORDER BY a.score, u.last_name
                LIMIT 20
                """).stream().map(row -> {
            long used = number(row, "attempts_used");
            long max = number(row, "max_attempts");
            return new AtRiskLearner(number(row, "user_id"), (String) row.get("first_name"),
                    (String) row.get("last_name"), number(row, "assessment_id"), (String) row.get("title"),
                    number(row, "score"), number(row, "passing_score"), used, max, Math.max(0, max - used));
        }).toList();
    }
    // Active users by id or role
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
    private static long number(Map<String, Object> row, String column) {
        return ((Number) row.get(column)).longValue();
    }
    private long count(String sql) {
        Long result = jdbcTemplate.queryForObject(sql, Long.class);
        return result == null ? 0 : result;
    }
    // Percent to one decimal place
    static double percent(long part, long total) {
        return total == 0 ? 0 : Math.round(part * 1000.0 / total) / 10.0;
    }
}
