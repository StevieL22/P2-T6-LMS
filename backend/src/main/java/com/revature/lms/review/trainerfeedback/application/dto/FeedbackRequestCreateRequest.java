package com.revature.lms.review.trainerfeedback.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/** Trainer: open a feedback request on one of their courses (message and close date optional). */
public record FeedbackRequestCreateRequest(
        @Schema(example = "9101") @NotNull @Positive Long courseId,
        @Schema(example = "Please rate my teaching in week 1") @Size(max = 500, message = "Message must be 500 characters or fewer") String message,
        @Schema(description = "Optional; must be in the future", example = "2026-12-20T17:00:00Z") OffsetDateTime closesAt) {
}
