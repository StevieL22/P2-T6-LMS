package com.revature.lms.enrolment.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * Body of POST /assessments/{id}/attempts (enrolled LEARNER).
 * Unanswered questions may be left out; they score zero.
 */
public record SubmitAttemptRequest(
        @NotEmpty @Valid List<Answer> answers
) {
    public record Answer(@NotNull Long questionId, @NotNull Long selectedOptionId) {}
}
