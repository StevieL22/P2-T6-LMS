package com.revature.lms.assessment.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Body of POST /api/v1/courses/{courseId}/assessments: a whole quiz in one request. */
public record CreateAssessmentRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 2000) String description,
        @NotNull @Min(0) @Max(100) Long passingScore,
        @NotNull @Min(1) @Max(10) Long maxAttempts,
        @NotEmpty @Size(max = 50) List<@Valid QuestionRequest> questions
) {
}
