package com.revature.lms.assessment.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

/**
 * Body of PATCH /api/v1/assessments/{id}/settings. Allowed even while PUBLISHED (questions are not).
 * Send all three fields: null timeLimitMinutes = no time limit, null dueAt = no due date.
 */
public record UpdateSettingsRequest(
        @NotNull @Min(1) @Max(10) Long maxAttempts,
        @Min(1) @Max(600) Long timeLimitMinutes,
        OffsetDateTime dueAt
) {
}
