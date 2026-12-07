package com.revature.lms.review.application.dto;

/** Trainer view of one of their courses: summary plus a page of approved reviews. */
public record CourseFeedbackResponse(RatingSummaryResponse summary, PageResponse<PublicReviewResponse> reviews) {
}
