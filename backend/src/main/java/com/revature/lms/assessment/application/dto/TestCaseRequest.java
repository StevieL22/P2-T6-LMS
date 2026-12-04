package com.revature.lms.assessment.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * One test of a CODING question: {@code input} is sent to the program's stdin, its stdout must equal
 * {@code expectedOutput} (line endings and trailing spaces ignored). sample = shown to learners.
 */
public record TestCaseRequest(
        @NotNull @Size(max = 10_000) String input,
        @NotNull @Size(max = 10_000) String expectedOutput,
        boolean sample
) {
}
