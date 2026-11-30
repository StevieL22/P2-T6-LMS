package com.revature.lms.enrolment.dto;

import com.revature.lms.enrolment.domain.QuestionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * One question in a new assessment. Questions are stored in list order.
 * Service rule (not expressible as an annotation): exactly one option must have correct = true.
 */
public record QuestionRequest(
        @NotBlank @Size(max = 2000) String text,
        @NotNull QuestionType type,
        @Positive int points,
        @Size(min = 2, max = 6) @Valid List<OptionRequest> options
) {}
