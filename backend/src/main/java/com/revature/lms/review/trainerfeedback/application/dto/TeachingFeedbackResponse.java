package com.revature.lms.review.trainerfeedback.application.dto;

import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackRequestStatus;
import java.time.OffsetDateTime;
import java.util.List;

/** Trainer: one request with ANONYMOUS results. averages and comments are only filled when responseCount >= minimumResponses
 * (3), so a single learner can never be identified. Comments come without dates, sorted alphabetically. No learner data. */
public record TeachingFeedbackResponse(
        Long requestId,
        Long courseId,
        String courseName,
        FeedbackRequestStatus status,
        String message,
        OffsetDateTime opensAt,
        OffsetDateTime closesAt,
        OffsetDateTime closedAt,
        int responseCount,
        int minimumResponses,
        boolean resultsAvailable,
        CategoryAverages averages,
        List<String> comments) {
}
