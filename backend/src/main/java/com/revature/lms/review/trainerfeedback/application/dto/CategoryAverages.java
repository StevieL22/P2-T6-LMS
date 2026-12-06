package com.revature.lms.review.trainerfeedback.application.dto;

/** Average per category, 1 decimal; null when nobody answered that category. */
public record CategoryAverages(
        Double overall,
        Double clarity,
        Double pace,
        Double helpfulness,
        Double engagement) {
}
