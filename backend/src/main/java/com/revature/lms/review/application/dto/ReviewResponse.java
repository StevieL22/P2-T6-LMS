package com.revature.lms.review.application.dto;

import com.revature.lms.review.domain.enums.ReviewStatus;

import java.time.OffsetDateTime;

/** Full review, for its author ("My reviews") and for admins (moderation queue). */
public record ReviewResponse(
        Long reviewId,
        Long enrolmentId,
        Long courseId,
        String courseName,
        Long learnerId,
        String reviewerName,
        int rating,
        String comment,
        ReviewStatus status,
        String rejectionReason,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        OffsetDateTime moderatedAt) {
}
