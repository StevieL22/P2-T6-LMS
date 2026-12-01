package com.revature.lms.review.application.dto;

/** Average of approved ratings for a course, rounded to one decimal place. */
public record RatingSummaryResponse(Long courseId, double averageRating, long reviewCount) {
}
