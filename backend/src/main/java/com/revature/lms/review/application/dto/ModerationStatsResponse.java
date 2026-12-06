package com.revature.lms.review.application.dto;

/** Admin stat cards: active reviews per status. */
public record ModerationStatsResponse(long pending, long approved, long rejected, long total) {
}
