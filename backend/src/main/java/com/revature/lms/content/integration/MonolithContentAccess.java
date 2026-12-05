package com.revature.lms.content.integration;

import com.revature.lms.content.service.ContentAccess;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Resolves M3 access from the existing M2 course and enrollment tables. */
@Component
@Profile("!m3-demo & !test")
class MonolithContentAccess implements ContentAccess {

    private final JdbcTemplate jdbc;

    MonolithContentAccess(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Course> findCourse(long courseId) {
        return jdbc.query("""
                SELECT trainer_id, status, is_active
                FROM monolith.course
                WHERE course_id = ?
                """, (row, index) -> {
            String status = row.getString("status");
            Boolean activeFlag = row.getObject("is_active", Boolean.class);
            boolean active = !Boolean.FALSE.equals(activeFlag) && !"ARCHIVED".equals(status);
            boolean published = "AVAILABLE".equals(status) || "PUBLISHED".equals(status);
            return new Course(row.getLong("trainer_id"), published, active);
        }, courseId).stream().findFirst();
    }

    @Override
    public Optional<Long> findEligibleEnrollment(long courseId, long learnerId) {
        return jdbc.query("""
                SELECT enrollment_id
                FROM monolith.enrollment
                WHERE course_id = ? AND user_id = ? AND status IN ('ACTIVE', 'COMPLETED')
                """, (row, index) -> row.getLong("enrollment_id"), courseId, learnerId)
                .stream().findFirst();
    }

}
