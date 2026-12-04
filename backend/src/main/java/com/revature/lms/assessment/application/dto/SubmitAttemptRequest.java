package com.revature.lms.assessment.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Body of POST /api/v1/attempts/{attemptId}/submit: per question, the option the learner picked
 * (choice questions) or the code they wrote (CODING questions). Questions left out score 0.
 * An empty list is allowed (e.g. time is nearly up).
 */
public record SubmitAttemptRequest(
        @NotNull @Size(max = 50) List<@Valid Answer> answers
) {

    public record Answer(@NotNull Long questionId, Long selectedOptionId, @Size(max = 20_000) String code) {

        /** A choice answer. */
        public Answer(Long questionId, Long selectedOptionId) {
            this(questionId, selectedOptionId, null);
        }

        /** Each answer is EITHER an option (choice question) OR code (CODING question) - never both, never neither. */
        @JsonIgnore
        @AssertTrue(message = "must have either a selectedOptionId or code (exactly one)")
        public boolean isOptionOrCode() {
            return (selectedOptionId == null) != (code == null);
        }
    }
}
