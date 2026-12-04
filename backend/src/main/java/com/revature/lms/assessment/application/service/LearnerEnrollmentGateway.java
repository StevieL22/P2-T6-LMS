package com.revature.lms.assessment.application.service;

/**
 * What the assessment module needs to know about enrolments. My implementation is
 * repository/JdbcLearnerEnrollmentGateway (plain SQL on monolith.enrollment).
 */
public interface LearnerEnrollmentGateway {

    /** True only if the learner has an ACTIVE enrolment in the course. */
    boolean isActivelyEnrolled(Long userId, Long courseId);
}
