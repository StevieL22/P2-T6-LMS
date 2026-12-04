package com.revature.lms.assessment.application.dto;

import com.revature.lms.assessment.domain.enums.QuestionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * One question sent by the trainer; stored in list order.
 * "Exactly one correct option" can't be written as an annotation, so AssessmentService checks it.
 */
public record QuestionRequest(
        @NotBlank @Size(max = 2000) String prompt,
        @NotNull QuestionType type,
        @NotNull @Min(1) @Max(100) Long points,
        @NotNull @Size(min = 2, max = 6) List<@Valid OptionRequest> options
) {
}
