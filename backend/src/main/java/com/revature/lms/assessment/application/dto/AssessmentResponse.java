package com.revature.lms.assessment.application.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.revature.lms.assessment.domain.enums.AssessmentStatus;
import com.revature.lms.assessment.domain.enums.QuestionType;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * A full quiz with its questions and options.
 * OptionView.correct is filled in only for the course's trainer and admins; for learners it is
 * ALWAYS null, so the correct answers can never reach a learner's browser.
 * acceptingAttempts = PUBLISHED and the due date (if any) has not passed - what the UI uses to
 * show or hide the "Start" button.
 */
public record AssessmentResponse(
        Long id,
        Long courseId,
        String title,
        String description,
        Long passingScore,
        Long maxAttempts,
        Long timeLimitMinutes,
        OffsetDateTime dueAt,
        AssessmentStatus status,
        boolean acceptingAttempts,
        long totalPoints,
        OffsetDateTime publishedAt,
        List<QuestionView> questions
) {

    public record QuestionView(Long id, String prompt, QuestionType type, Long points, Long position,
                               List<OptionView> options) {
    }

    /**
     * correct is null for learners, and NON_NULL leaves the key out of the JSON completely,
     * so a learner's response contains nothing that hints at the answer.
     */
    public record OptionView(Long id, String text, Long position,
                             @JsonInclude(JsonInclude.Include.NON_NULL) Boolean correct) {
    }
}
