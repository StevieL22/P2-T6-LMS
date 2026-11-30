package com.revature.lms.enrolment.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Body of POST /courses/{courseId}/assessments (owner TRAINER or ADMIN). */
public record CreateAssessmentRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 2000) String description,
        @Min(0) @Max(100) int passMarkPercent,
        @Positive Integer timeLimitMinutes,   // null = no time limit
        @Positive Integer maxAttempts,        // null = unlimited attempts
        @NotEmpty @Valid List<QuestionRequest> questions
) {}
