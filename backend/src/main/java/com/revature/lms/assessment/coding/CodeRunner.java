package com.revature.lms.assessment.coding;

import com.revature.lms.assessment.domain.enums.CodeLanguage;

import java.util.List;

/**
 * Compiles a learner's program once and runs it once per input (each input goes to stdin).
 * An interface so the services can be tested with a fake, and the process runner could later be
 * swapped for a real sandbox (e.g. a container service) without touching the grading code.
 */
@FunctionalInterface
public interface CodeRunner {

    /** outputs has one entry per input, in the same order (empty when the code didn't compile). */
    CodeRunResult run(CodeLanguage language, String sourceCode, List<String> inputs);
}
