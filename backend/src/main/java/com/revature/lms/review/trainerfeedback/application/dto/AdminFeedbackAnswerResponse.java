package com.revature.lms.review.trainerfeedback.application.dto;

import java.time.OffsetDateTime;

/** Admin only: one answer with the learner's name and e-mail (for abuse cases). */
public record AdminFeedbackAnswerResponse(
        Long responseId,
        Long learnerId,
        String learnerName,
        String learnerEmail,
        Integer overall,
        Integer clarity,
        Integer pace,
        Integer helpfulness,
        Integer engagement,
        String comment,
        OffsetDateTime createdAt) {
}
