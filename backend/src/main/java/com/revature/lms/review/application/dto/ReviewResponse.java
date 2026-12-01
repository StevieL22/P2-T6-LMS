package com.revature.lms.review.application.dto;

import com.revature.lms.review.domain.entity.Review;
import com.revature.lms.review.domain.enums.ReviewStatus;

import java.time.OffsetDateTime;

public record ReviewResponse(
        Long reviewId,
        Long enrollmentId,
        int rating,
        String comment,
        ReviewStatus status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public static ReviewResponse from(Review review) {
        return new ReviewResponse(
                review.getId(),
                review.getEnrollmentId(),
                review.getRating().intValue(),
                review.getComment(),
                review.getStatus(),
                review.getCreatedAt(),
                review.getUpdatedAt());
    }
}
