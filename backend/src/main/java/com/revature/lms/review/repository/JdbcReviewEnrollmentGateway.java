package com.revature.lms.review.repository;

import com.revature.lms.review.application.service.EnrollmentGateway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Read-only SQL lookup of monolith.enrollment (M4's table) until M4's enrolment service is on develop.
 * Named with a "Review" prefix so its bean name can never clash with an M4 class.
 */
@Component
public class JdbcReviewEnrollmentGateway implements EnrollmentGateway {

    private static final String FIND_BY_ID = """
            SELECT enrollment_id, user_id, course_id, status, completed_at
            FROM monolith.enrollment WHERE enrollment_id = ?
            """;

    private static final String FIND_COMPLETED_BY_USER = """
            SELECT e.enrollment_id, e.course_id, c.name AS course_name, e.completed_at
            FROM monolith.enrollment e
            JOIN monolith.course c ON c.course_id = e.course_id
            WHERE e.user_id = ? AND UPPER(e.status) = 'COMPLETED'
            ORDER BY e.completed_at DESC, e.enrollment_id DESC
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcReviewEnrollmentGateway(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<EnrollmentInfo> findById(Long enrollmentId) {
        return jdbcTemplate.query(FIND_BY_ID, rs -> rs.next()
                ? Optional.of(new EnrollmentInfo(
                        rs.getLong("enrollment_id"),
                        rs.getLong("user_id"),
                        rs.getLong("course_id"),
                        rs.getString("status"),
                        rs.getObject("completed_at", OffsetDateTime.class)))
                : Optional.empty(), enrollmentId);
    }

    @Override
    public List<CompletedEnrollment> findCompletedByUser(Long userId) {
        return jdbcTemplate.query(FIND_COMPLETED_BY_USER, (rs, row) -> new CompletedEnrollment(
                rs.getLong("enrollment_id"),
                rs.getLong("course_id"),
                rs.getString("course_name"),
                rs.getObject("completed_at", OffsetDateTime.class)), userId);
    }
}
