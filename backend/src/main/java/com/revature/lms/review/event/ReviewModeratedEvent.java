package com.revature.lms.review.event;

import com.revature.lms.review.domain.enums.ReviewStatus;

import java.time.Instant;

/**
 * Published when an admin approves or rejects a review (status APPROVED or REJECTED; reason only for
 * REJECTED). Published inside the transaction: listen with {@code @TransactionalEventListener} to react
 * only after it is committed. Stable contract for other modules (M6 notifications).
 */
public record ReviewModeratedEvent(
        Long reviewId,
        Long enrolmentId,
        Long courseId,
        String courseName,
        Long learnerId,
        ReviewStatus status,
        String reason,
        Long moderatorId,
        Instant occurredAt) {
}
