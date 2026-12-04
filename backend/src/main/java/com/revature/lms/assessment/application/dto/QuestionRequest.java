package com.revature.lms.assessment.application.dto;

import com.revature.lms.assessment.domain.enums.CodeLanguage;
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
 * Choice questions: 2-6 options with exactly one correct (AssessmentService checks it - it depends on the type).
 * CODING questions: no options; language, optional starter code, and 1-20 test cases with at least one sample.
 */
public record QuestionRequest(
        @NotBlank @Size(max = 2000) String prompt,
        @NotNull QuestionType type,
        @NotNull @Min(1) @Max(100) Long points,
        @Size(max = 6) List<@Valid OptionRequest> options,
        CodeLanguage language,
        @Size(max = 20_000) String starterCode,
        @Size(max = 20) List<@Valid TestCaseRequest> testCases
) {

    /** A choice question (the shape used before CODING questions existed). */
    public QuestionRequest(String prompt, QuestionType type, Long points, List<OptionRequest> options) {
        this(prompt, type, points, options, null, null, null);
    }

    public List<OptionRequest> optionsOrEmpty() {
        return options == null ? List.of() : options;
    }

    public List<TestCaseRequest> testCasesOrEmpty() {
        return testCases == null ? List.of() : testCases;
    }
}
