package com.revature.lms.review.application.service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * What the review module needs to know about an enrolment (table monolith.enrollment, owned by M4).
 * Reviews depend on this small interface instead of M4's classes, so the modules stay separate.
 * Today's implementation is JdbcReviewEnrollmentGateway (read-only SQL). When M4's enrolment
 * service is on develop, write an adapter that calls it - this interface stays the same.
 */
public interface EnrollmentGateway {

    /** M4's status value for a finished course (EnrolmentStatus.COMPLETED). */
    String COMPLETED = "COMPLETED";

    Optional<EnrollmentInfo> findById(Long enrollmentId);

    /** A learner's enrolments except CANCELLED, with course name and trainer: completed first (newest first), then in progress. */
    List<LearnerEnrollment> findByUser(Long userId);

    record EnrollmentInfo(Long enrollmentId, Long userId, Long courseId, String status, OffsetDateTime completedAt) {
        public boolean isCompleted() {
            return COMPLETED.equalsIgnoreCase(status);
        }
    }

    record LearnerEnrollment(Long enrollmentId, Long courseId, String courseName, Long trainerId, String status,
                             OffsetDateTime completedAt) {
        public boolean isCompleted() {
            return COMPLETED.equalsIgnoreCase(status);
        }
    }
}
