package com.revature.lms.review.trainerfeedback.event;

import java.time.Instant;
import java.util.List;

/**
 * Published when a trainer opens a feedback request. learnerIds = learners ACTIVE or COMPLETED in the course
 * (who should be asked). Published inside the transaction: listen with {@code @TransactionalEventListener}
 * to react only after commit. Stable contract for M6. It never contains answers.
 */
public record FeedbackRequestedEvent(
        Long requestId,
        Long courseId,
        String courseName,
        Long trainerId,
        String message,
        Instant closesAt,
        List<Long> learnerIds,
        Instant occurredAt) {
}
