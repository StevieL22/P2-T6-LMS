package com.revature.lms.review.trainerfeedback.repository;

import com.revature.lms.review.trainerfeedback.application.service.FeedbackEnrollmentGateway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/** Read-only SQL on monolith.enrollment (M4's table). Prefix "Feedback" keeps the bean name unique. */
@Component
public class JdbcFeedbackEnrollmentGateway implements FeedbackEnrollmentGateway {

    private static final String ENROLLED = "UPPER(COALESCE(status, '')) IN ('ACTIVE', 'COMPLETED')";

    private final JdbcTemplate jdbcTemplate;

    public JdbcFeedbackEnrollmentGateway(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean isEnrolled(Long learnerId, Long courseId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM monolith.enrollment WHERE user_id = ? AND course_id = ? AND " + ENROLLED,
                Integer.class, learnerId, courseId);
        return count != null && count > 0;
    }

    @Override
    public List<Long> enrolledCourseIds(Long learnerId) {
        return jdbcTemplate.queryForList(
                "SELECT DISTINCT course_id FROM monolith.enrollment WHERE user_id = ? AND " + ENROLLED + " ORDER BY course_id",
                Long.class, learnerId);
    }

    @Override
    public List<Long> enrolledLearnerIds(Long courseId) {
        return jdbcTemplate.queryForList(
                "SELECT DISTINCT user_id FROM monolith.enrollment WHERE course_id = ? AND " + ENROLLED + " ORDER BY user_id",
                Long.class, courseId);
    }
}
