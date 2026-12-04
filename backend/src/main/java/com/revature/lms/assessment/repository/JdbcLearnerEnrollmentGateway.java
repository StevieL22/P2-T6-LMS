package com.revature.lms.assessment.repository;

import com.revature.lms.assessment.application.service.LearnerEnrollmentGateway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * My own read-only implementation of LearnerEnrollmentGateway: one SQL query on monolith.enrollment.
 * (Named differently from the review package's JdbcEnrollmentGateway so the two Spring beans don't clash.)
 */
@Component
public class JdbcLearnerEnrollmentGateway implements LearnerEnrollmentGateway {

    private static final String SQL = """
            SELECT count(*) FROM monolith.enrollment
            WHERE user_id = ? AND course_id = ? AND status = 'ACTIVE'
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcLearnerEnrollmentGateway(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean isActivelyEnrolled(Long userId, Long courseId) {
        Long count = jdbcTemplate.queryForObject(SQL, Long.class, userId, courseId);
        return count != null && count > 0;
    }
}
