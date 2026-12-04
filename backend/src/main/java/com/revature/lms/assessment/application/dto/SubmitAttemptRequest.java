package com.revature.lms.assessment.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Body of POST /api/v1/attempts/{attemptId}/submit: the option the learner picked per question.
 * Questions left out score 0. An empty list is allowed (e.g. time is nearly up).
 */
public record SubmitAttemptRequest(
        @NotNull @Size(max = 50) List<@Valid Answer> answers
) {

    public record Answer(@NotNull Long questionId, @NotNull Long selectedOptionId) {
    }
}
