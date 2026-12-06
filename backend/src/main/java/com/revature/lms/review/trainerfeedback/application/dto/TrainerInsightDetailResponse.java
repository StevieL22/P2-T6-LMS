package com.revature.lms.review.trainerfeedback.application.dto;

import java.util.List;

/** Admin: a trainer's summary plus every request with every answer (read-only). */
public record TrainerInsightDetailResponse(
        TrainerInsightResponse trainer,
        List<AdminFeedbackRequestResponse> requests) {
}
