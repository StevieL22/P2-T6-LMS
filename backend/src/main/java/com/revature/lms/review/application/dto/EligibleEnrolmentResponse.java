package com.revature.lms.review.application.dto;

import com.revature.lms.review.domain.enums.ReviewStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

/**
 * One of the learner's enrolments on the "Courses you can review" page (GET /api/v1/reviews/eligible).
 * canReview is true only for a COMPLETED enrolment without a review; an ACTIVE one is shown greyed out.
 */
public record EligibleEnrolmentResponse(
        Long enrolmentId,
        Long courseId,
        String courseName,
        @Schema(example = "Tara T.") String trainerName,
        @Schema(example = "COMPLETED", description = "M4's enrolment status: ACTIVE or COMPLETED") String enrolmentStatus,
        OffsetDateTime completedAt,
        boolean canReview,
        @Schema(description = "null when the learner has not reviewed this course") Long reviewId,
        ReviewStatus reviewStatus) {
}
