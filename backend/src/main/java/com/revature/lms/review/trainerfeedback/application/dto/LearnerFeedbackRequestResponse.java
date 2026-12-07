package com.revature.lms.review.trainerfeedback.application.dto;

import java.time.OffsetDateTime;

/** Learner: an open request on one of my courses, and whether I already answered it. */
public record LearnerFeedbackRequestResponse(
        Long requestId,
        Long courseId,
        String courseName,
        String trainerName,
        String message,
        OffsetDateTime closesAt,
        boolean answered) {
}
