package com.revature.lms.content.demo;

import java.util.Optional;

import com.revature.lms.content.service.ContentAccess;
import com.revature.lms.content.service.ContentException;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/** Small read-only substitute for M2 and M4 used by the local demonstration profile. */
@Component
@Profile("dev & m3-demo & !prod & !stage")
class DemoContentAccess implements ContentAccess {

    private final JdbcTemplate jdbc;

    DemoContentAccess(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        if (!"lms_m3_demo".equals(jdbc.queryForObject("SELECT current_database()", String.class))) {
            throw new IllegalStateException("The M3 demo profile requires the dedicated lms_m3_demo database.");
        }
    }

    @Override
    public Optional<Course> findCourse(long courseId) {
        // The demo can only see dedicated fixture courses owned by the demo trainer.
        return jdbc.query("""
                SELECT c.trainer_id, c.status, c.is_active
                FROM monolith.course c JOIN monolith."user" u ON c.trainer_id = u.user_id
                WHERE c.course_id = ? AND u.email = 'm3-trainer@example.test'
                    AND c.name LIKE '[M3 DEMO] %'
                """, (row, index) -> {
            String status = row.getString("status");
            Boolean activeFlag = row.getObject("is_active", Boolean.class);
            boolean active = !Boolean.FALSE.equals(activeFlag) && !"ARCHIVED".equals(status);
            boolean published = "AVAILABLE".equals(status) || "PUBLISHED".equals(status);
            return new Course(row.getLong("trainer_id"), published, active);
        }, courseId)
                .stream().findFirst();
    }

    @Override
    public Optional<Long> findEligibleEnrollment(long courseId, long learnerId) {
        return jdbc.query("""
                SELECT enrollment_id FROM monolith.enrollment
                WHERE course_id = ? AND user_id = ? AND status IN ('ACTIVE', 'COMPLETED')
                """, (row, index) -> row.getLong("enrollment_id"), courseId, learnerId).stream().findFirst();
    }

    @Override
    public long userId(Authentication authentication) {
        return jdbc.query("""
                SELECT user_id FROM monolith."user" WHERE email = ? AND is_active
                """, (row, index) -> row.getLong("user_id"), authentication.getName() + "@example.test")
                .stream().findFirst().orElseThrow(() -> new ContentException(HttpStatus.FORBIDDEN,
                        "The local demo account has not been seeded."));
    }
}
