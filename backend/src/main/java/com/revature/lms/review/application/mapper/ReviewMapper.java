package com.revature.lms.review.application.mapper;

import com.revature.lms.review.application.dto.PublicReviewResponse;
import com.revature.lms.review.application.dto.ReviewResponse;
import com.revature.lms.review.domain.entity.Review;

/** Entity -> DTO. Entities never leave the service layer. */
public final class ReviewMapper {

    public static ReviewResponse toResponse(Review review, String courseName, String reviewerName) {
        return new ReviewResponse(
                review.getId(),
                review.getEnrollmentId(),
                review.getCourseId(),
                courseName,
                review.getUserId(),
                reviewerName,
                review.getRating().intValue(),
                review.getComment(),
                review.getStatus(),
                review.getRejectionReason(),
                review.getCreatedAt(),
                review.getUpdatedAt(),
                review.getModeratedAt());
    }

    public static PublicReviewResponse toPublic(Review review, String reviewerName) {
        return new PublicReviewResponse(
                review.getId(),
                review.getRating().intValue(),
                review.getComment(),
                reviewerName,
                review.getCreatedAt(),
                review.getUpdatedAt());
    }

    private ReviewMapper() {
    }
}
