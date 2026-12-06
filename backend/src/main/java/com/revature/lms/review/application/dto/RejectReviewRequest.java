package com.revature.lms.review.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Admin's reason for rejecting a review; the learner sees it on "My reviews". */
public record RejectReviewRequest(
        @Schema(description = "Why the review was rejected (5-500 characters)", example = "Please remove the phone number.")
        @NotBlank(message = "reason is required")
        @Size(min = 5, max = 500, message = "reason must be between 5 and 500 characters")
        String reason) {
}
