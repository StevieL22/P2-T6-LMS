package com.revature.lms.assessment.dto;

import com.revature.lms.assessment.domain.AssessmentStatus;
import com.revature.lms.assessment.domain.QuestionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

public final class AssessmentDtos {

    private AssessmentDtos() {
    }

    public record CreateAssessmentRequest(
            @NotBlank @Size(max = 255) String title,
            @Size(max = 4000) String description,
            @Min(0) @Max(100) int passMarkPercent,
            @Positive Integer timeLimitMinutes,
            @Positive Integer maxAttempts,
            @NotEmpty @Size(max = 100) List<@Valid QuestionRequest> questions
    ) {
    }

    public record QuestionRequest(
            @NotBlank @Size(max = 4000) String text,
            @NotNull QuestionType type,
            @Positive int points,
            @NotEmpty @Size(max = 20) List<@Valid OptionRequest> options
    ) {
    }

    public record OptionRequest(
            @NotBlank @Size(max = 500) String text,
            boolean correct
    ) {
    }

    public record SubmitAttemptRequest(
            @NotNull List<@Valid AnswerRequest> answers
    ) {
    }

    public record AnswerRequest(
            @NotNull Long questionId,
            Long selectedOptionId
    ) {
    }

    public record OptionView(Long id, String text, long order, Boolean correct) {
    }

    public record QuestionView(Long id, String text, QuestionType type, int points, long order,
                               List<OptionView> options) {
    }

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
    }

    public record AssessmentSummaryResponse(
            Long id,
            Long courseId,
            String title,
            String description,
            int passMarkPercent,
            Integer timeLimitMinutes,
            Integer maxAttempts,
            AssessmentStatus status,
            int questionCount
    ) {
    }

    public record QuestionResult(Long questionId, Long selectedOptionId, boolean correct, int pointsAwarded) {
    }

    public record AttemptResultResponse(
            Long attemptId,
            Long assessmentId,
            int attemptNumber,
            int score,
            int maxScore,
            double scorePercent,
            boolean passed,
            OffsetDateTime submittedAt,
            List<QuestionResult> questionResults
    ) {
    }

    /** One row of GET /assessments/{id}/attempts: a learner's attempt, as the course trainer or an admin sees it. */
    public record AssessmentAttemptResponse(
            Long attemptId,
            Long assessmentId,
            Long learnerId,
            String learnerName,
            String learnerEmail,
            int attemptNumber,
            int score,
            int maxScore,
            double scorePercent,
            boolean passed,
            OffsetDateTime submittedAt
    ) {
    }
}
