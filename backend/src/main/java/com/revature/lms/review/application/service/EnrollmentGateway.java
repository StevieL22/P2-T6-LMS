package com.revature.lms.review.application.service;

import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * What the review module needs to know about an enrolment (owned by M4).
 * Reviews depend on this small interface instead of M4's classes, so the modules stay separate.
 * When M4's EnrollmentService is merged, replace JdbcEnrollmentGateway with an adapter that calls it.
 */
public interface EnrollmentGateway {

    Optional<EnrollmentInfo> findById(Long enrollmentId);

    record EnrollmentInfo(Long enrollmentId, Long userId, Long courseId, OffsetDateTime completedAt) {

        public boolean isCompleted() {
            return completedAt != null;
        }
    }
}
