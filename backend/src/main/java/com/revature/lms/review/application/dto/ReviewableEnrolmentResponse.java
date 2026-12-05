package com.revature.lms.review.application.dto;

import com.revature.lms.review.domain.enums.ReviewStatus;

import java.time.OffsetDateTime;

/** One of the learner's COMPLETED enrolments; reviewId/reviewStatus are null when not reviewed yet. */
public record ReviewableEnrolmentResponse(
        Long enrolmentId,
        Long courseId,
        String courseName,
        OffsetDateTime completedAt,
        Long reviewId,
        ReviewStatus reviewStatus) {
}
