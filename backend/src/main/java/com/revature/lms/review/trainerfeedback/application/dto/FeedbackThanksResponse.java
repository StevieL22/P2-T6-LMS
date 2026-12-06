package com.revature.lms.review.trainerfeedback.application.dto;

/** Learner: answer saved. */
public record FeedbackThanksResponse(
        Long requestId,
        String courseName,
        String message) {
}
