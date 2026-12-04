package com.revature.lms.assessment.application.dto;

import com.revature.lms.assessment.domain.enums.AttemptStatus;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * One attempt and its result. While IN_PROGRESS (or EXPIRED) the result fields are null.
 * Each AnswerResult says whether the learner's OWN choice was right - it never says which option
 * was the correct one, so results can't be shared as an answer key.
 */
public record AttemptResultResponse(
        Long attemptId,
        Long assessmentId,
        Long userId,
        Long attemptNumber,
        AttemptStatus status,
        OffsetDateTime startedAt,
        OffsetDateTime deadlineAt,
        OffsetDateTime submittedAt,
        Long score,
        Long earnedPoints,
        Long totalPoints,
        Long passingScore,
        Boolean passed,
        List<AnswerResult> answers
) {

    public record AnswerResult(Long questionId, Long selectedOptionId, boolean correct, Long pointsAwarded) {
    }
}
