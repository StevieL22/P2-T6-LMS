package com.revature.lms.assessment.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * A whole quiz in one request. Used by POST /api/v1/courses/{courseId}/assessments (create) and
 * PUT /api/v1/assessments/{id} (replace everything while the quiz is still a DRAFT).
 */
public record CreateAssessmentRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 2000) String description,
        @NotNull @Min(0) @Max(100) Long passingScore,
        @NotNull @Min(1) @Max(10) Long maxAttempts,
        /** Optional. Minutes a learner has from starting an attempt to submitting it (1-600). */
        @Min(1) @Max(600) Long timeLimitMinutes,
        /** Optional. After this moment no new attempts can be started. Must be in the future. */
        OffsetDateTime dueAt,
        @NotEmpty @Size(max = 50) List<@Valid QuestionRequest> questions
) {
}
