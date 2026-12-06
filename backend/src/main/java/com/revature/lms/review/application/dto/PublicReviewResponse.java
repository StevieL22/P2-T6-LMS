package com.revature.lms.review.application.dto;

import java.time.OffsetDateTime;

/** An approved review as anyone may see it: no ids of the learner or enrolment, name shown as "First L.". */
public record PublicReviewResponse(
        Long reviewId,
        int rating,
        String comment,
        String reviewerName,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
