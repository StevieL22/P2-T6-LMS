package com.revature.lms.review.application.dto;

import com.revature.lms.review.domain.enums.ReviewStatus;
import jakarta.validation.constraints.NotNull;

/** Admin decision: APPROVED or REJECTED. */
public record ModerateReviewRequest(@NotNull(message = "decision is required") ReviewStatus decision) {
}
