package com.revature.lms.assessment.application.dto;

import com.revature.lms.assessment.domain.enums.AssessmentStatus;

import java.time.OffsetDateTime;

/** One row in a course's list of quizzes: no questions, so the list stays small and answer-free. */
public record AssessmentSummaryResponse(
        Long id,
        Long courseId,
        String title,
        AssessmentStatus status,
        boolean acceptingAttempts,
        Long passingScore,
        Long maxAttempts,
        Long timeLimitMinutes,
        OffsetDateTime dueAt,
        int questionCount,
        long totalPoints,
        OffsetDateTime publishedAt
) {
}
