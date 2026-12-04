package com.revature.lms.assessment.repository;

import com.revature.lms.assessment.application.service.CourseGateway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * My own read-only implementation of CourseGateway: one SQL query on monolith.course.
 * If a course service is added later, only this class changes; AssessmentService stays the same.
 */
@Component
public class JdbcCourseGateway implements CourseGateway {

    private static final String SQL = """
            SELECT course_id, trainer_id, name
            FROM monolith.course
            WHERE course_id = ? AND is_active = true
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcCourseGateway(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<CourseSummary> findCourse(Long courseId) {
        return jdbcTemplate.query(SQL, rs -> rs.next()
                ? Optional.of(new CourseSummary(rs.getLong("course_id"), rs.getLong("trainer_id"), rs.getString("name")))
                : Optional.empty(), courseId);
    }
}
