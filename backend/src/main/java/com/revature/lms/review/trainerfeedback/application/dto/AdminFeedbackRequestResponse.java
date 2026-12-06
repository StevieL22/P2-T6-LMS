package com.revature.lms.review.trainerfeedback.application.dto;

import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackRequestStatus;
import java.time.OffsetDateTime;
import java.util.List;

/** Admin: one request with all its answers, including who wrote them. */
public record AdminFeedbackRequestResponse(
        Long requestId,
        Long courseId,
        String courseName,
        FeedbackRequestStatus status,
        String message,
        OffsetDateTime opensAt,
        OffsetDateTime closesAt,
        OffsetDateTime closedAt,
        OffsetDateTime createdAt,
        int responseCount,
        CategoryAverages averages,
        List<AdminFeedbackAnswerResponse> responses) {
}
