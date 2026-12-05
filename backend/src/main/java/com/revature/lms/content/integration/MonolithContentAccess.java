package com.revature.lms.content.integration;

import com.revature.lms.content.service.ContentAccess;
import com.revature.lms.content.service.ContentException;
import com.revature.lms.identity.security.LmsUserPrincipal;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Resolves M3 access from the existing M2 course and enrollment tables. */
@Component
@Profile("!test")
class MonolithContentAccess implements ContentAccess {

    private final JdbcTemplate jdbc;

    MonolithContentAccess(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long userId(Authentication authentication) {
        // Spring Security erases credentials after authentication. M1's principal retains the user ID.
        if (authentication.getPrincipal() instanceof LmsUserPrincipal principal
                && principal.userId() != null && principal.userId() > 0) {
            return principal.userId();
        }
        throw new ContentException(HttpStatus.FORBIDDEN, "Invalid user identity.");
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
