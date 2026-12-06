package com.revature.lms.review.trainerfeedback.application.dto;

import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackTrend;
import java.time.OffsetDateTime;

/** Admin: one trainer's feedback at a glance (needsAttention = overall < 3.0 with 3+ answers). */
public record TrainerInsightResponse(
        Long trainerId,
        String trainerName,
        int courseCount,
        int requestCount,
        int responseCount,
        CategoryAverages averages,
        OffsetDateTime lastRequestAt,
        FeedbackTrend trend,
        Double trendDelta,
        boolean needsAttention) {
}
