package com.revature.lms.review.trainerfeedback.application.service;

import java.util.List;

/**
 * Who may answer a trainer feedback request: learners enrolled in the course with M4 status ACTIVE or
 * COMPLETED (the same rule M3 uses for content access). Read-only over monolith.enrollment (M4's table);
 * when M4 offers a service, write an adapter - this interface stays the same.
 */
public interface FeedbackEnrollmentGateway {

    boolean isEnrolled(Long learnerId, Long courseId);

    /** Course ids the learner is ACTIVE or COMPLETED in, ascending. */
    List<Long> enrolledCourseIds(Long learnerId);

    /** Learner ids that are ACTIVE or COMPLETED in the course, ascending (who M6 should notify). */
    List<Long> enrolledLearnerIds(Long courseId);
}
