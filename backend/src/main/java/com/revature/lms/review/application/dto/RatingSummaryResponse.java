package com.revature.lms.review.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/** Approved, active reviews of a course: average to one decimal, count, and how many of each star (5 to 1). */
public record RatingSummaryResponse(
        Long courseId,
        String courseName,
        @Schema(example = "4.7") double averageRating,
        @Schema(example = "3") long reviewCount,
        @Schema(description = "Stars -> number of reviews, always keys 5,4,3,2,1", example = "{\"5\":2,\"4\":1,\"3\":0,\"2\":0,\"1\":0}")
        Map<Integer, Long> ratingCounts) {
}
