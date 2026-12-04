package com.revature.lms.assessment.application.dto;

import java.time.OffsetDateTime;

/**
 * Returned when a learner starts (or resumes) an attempt: everything the take-quiz page needs.
 * deadlineAt is set by the SERVER (null = no time limit); the page's countdown only displays it.
 * resumed = true when the learner already had an open attempt and got that one back.
 * assessment never contains the correct answers.
 */
public record AttemptStartResponse(
        Long attemptId,
        Long assessmentId,
        Long attemptNumber,
        Long maxAttempts,
        OffsetDateTime startedAt,
        OffsetDateTime deadlineAt,
        boolean resumed,
        AssessmentResponse assessment
) {
}
