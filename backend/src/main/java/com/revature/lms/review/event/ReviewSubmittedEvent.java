package com.revature.lms.review.event;

import java.time.Instant;

/**
 * Published when a learner writes a review (resubmitted = false) or edits one (resubmitted = true);
 * either way the review is now PENDING. Published inside the transaction: listen with
 * {@code @TransactionalEventListener} to react only after it is committed. Stable contract for other modules.
 */
public record ReviewSubmittedEvent(
        Long reviewId,
        Long enrolmentId,
        Long courseId,
        Long learnerId,
        int rating,
        boolean resubmitted,
        Instant occurredAt) {
}
