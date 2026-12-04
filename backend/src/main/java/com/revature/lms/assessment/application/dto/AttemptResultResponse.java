package com.revature.lms.assessment.application.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.revature.lms.assessment.domain.enums.AttemptStatus;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * One attempt and its result. While IN_PROGRESS (or EXPIRED) the result fields are null.
 * Each AnswerResult says whether the learner's OWN choice was right - it never says which option
 * was the correct one, so results can't be shared as an answer key. For CODING answers it gives the learner's
 * own code and how many tests passed - never the hidden tests' inputs or outputs.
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

    /** code / testsPassed / testsTotal: CODING answers only (left out of the JSON for choice answers). */
    public record AnswerResult(Long questionId, Long selectedOptionId, boolean correct, Long pointsAwarded,
                               @JsonInclude(JsonInclude.Include.NON_NULL) String code,
                               @JsonInclude(JsonInclude.Include.NON_NULL) Long testsPassed,
                               @JsonInclude(JsonInclude.Include.NON_NULL) Long testsTotal) {

        /** A choice answer. */
        public AnswerResult(Long questionId, Long selectedOptionId, boolean correct, Long pointsAwarded) {
            this(questionId, selectedOptionId, correct, pointsAwarded, null, null, null);
        }
    }
}
