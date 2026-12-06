package com.revature.lms.review.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body for writing and editing a review. The service trims the comment and checks the same rules again. */
public record ReviewRequest(
        @Schema(description = "Stars, 1 to 5", example = "5", minimum = "1", maximum = "5")
        @NotNull(message = "rating is required")
        @Min(value = 1, message = "rating must be between 1 and 5")
        @Max(value = 5, message = "rating must be between 1 and 5")
        Integer rating,

        @Schema(description = "What the learner thought of the course (10-1000 characters)",
                example = "Clear explanations and the labs were really useful.")
        @NotBlank(message = "comment is required")
        @Size(min = 10, max = 1000, message = "comment must be between 10 and 1000 characters")
        String comment) {
}
