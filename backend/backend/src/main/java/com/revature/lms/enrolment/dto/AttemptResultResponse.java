package com.revature.lms.enrolment.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Returned after submitting an attempt, and by GET /attempts/{id} and attempt history. */
public record AttemptResultResponse(
        Long attemptId,
        Long assessmentId,
        int attemptNumber,
        int score,
        int maxScore,
        BigDecimal scorePercent,
        boolean passed,
        Instant submittedAt,
        List<QuestionResult> questionResults
) {
    public record QuestionResult(Long questionId, Long selectedOptionId, boolean correct, int pointsAwarded) {}
}
