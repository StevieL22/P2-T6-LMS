package com.revature.lms.review.repository;

import com.revature.lms.review.application.service.EnrollmentGateway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Temporary read-only lookup of monolith.enrollment until M4's EnrollmentService is on develop.
 */
@Component
public class JdbcEnrollmentGateway implements EnrollmentGateway {

    private static final String SQL = """
            SELECT enrollment_id, user_id, course_id, completed_at
            FROM monolith.enrollment WHERE enrollment_id = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcEnrollmentGateway(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<EnrollmentInfo> findById(Long enrollmentId) {
        return jdbcTemplate.query(SQL, rs -> rs.next()
                ? Optional.of(new EnrollmentInfo(
                        rs.getLong("enrollment_id"),
                        rs.getLong("user_id"),
                        rs.getLong("course_id"),
                        rs.getObject("completed_at", OffsetDateTime.class)))
                : Optional.empty(), enrollmentId);
    }
}
