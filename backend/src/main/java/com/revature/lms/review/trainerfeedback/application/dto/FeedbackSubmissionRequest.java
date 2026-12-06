package com.revature.lms.review.trainerfeedback.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Learner: one answer to a feedback request. Overall is required; the other categories are optional (1-5). */
public record FeedbackSubmissionRequest(
        @Schema(example = "5") @NotNull(message = "Overall rating is required") @Min(value = 1, message = "Ratings are 1 to 5") @Max(value = 5, message = "Ratings are 1 to 5") Integer overall,
        @Schema(example = "4") @Min(value = 1, message = "Ratings are 1 to 5") @Max(value = 5, message = "Ratings are 1 to 5") Integer clarity,
        @Schema(example = "3") @Min(value = 1, message = "Ratings are 1 to 5") @Max(value = 5, message = "Ratings are 1 to 5") Integer pace,
        @Schema(example = "5") @Min(value = 1, message = "Ratings are 1 to 5") @Max(value = 5, message = "Ratings are 1 to 5") Integer helpfulness,
        @Schema(example = "4") @Min(value = 1, message = "Ratings are 1 to 5") @Max(value = 5, message = "Ratings are 1 to 5") Integer engagement,
        @Schema(example = "Great examples, a bit fast at the end") @Size(max = 1000, message = "Comment must be 1000 characters or fewer") String comment) {
}
