package com.revature.lms.enrolment.dto;

import com.revature.lms.enrolment.domain.AssessmentStatus;
import com.revature.lms.enrolment.domain.QuestionType;
import java.util.List;

/**
 * Assessment as returned by GET /assessments/{id}.
 * For learners, OptionView.correct is always null so answers are never leaked.
 * For the owning trainer or an admin, it is filled in.
 */
public record AssessmentResponse(
        Long id,
        Long courseId,
        String title,
        String description,
        int passMarkPercent,
        Integer timeLimitMinutes,
        Integer maxAttempts,
        AssessmentStatus status,
        List<QuestionView> questions
) {
    public record QuestionView(Long id, String text, QuestionType type, int points, int order,
                               List<OptionView> options) {}

    public record OptionView(Long id, String text, int order, Boolean correct) {}
}
