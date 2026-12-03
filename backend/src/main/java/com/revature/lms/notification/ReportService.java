package com.revature.lms.notification;

import com.revature.lms.notification.NotificationDtos.ReportSummaryResponse;
import com.revature.lms.notification.NotificationDtos.UsersByRole;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

// Read-only counts over other modules' tables; plain SQL so M6 doesn't depend on their entities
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

    // Active users only, so the roles add up to totalUsers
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

    private long count(String sql) {
        Long result = jdbcTemplate.queryForObject(sql, Long.class);
        return result == null ? 0 : result;
    }

    // One decimal place, 0 when there's nothing to divide by
    static double percent(long part, long total) {
        return total == 0 ? 0 : Math.round(part * 1000.0 / total) / 10.0;
    }
}
