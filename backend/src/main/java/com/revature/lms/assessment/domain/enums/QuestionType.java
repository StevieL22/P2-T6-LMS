package com.revature.lms.assessment.domain.enums;

/** Supported question types. */
public enum QuestionType {
    /** 2 to 6 options, one correct. */
    SINGLE_CHOICE,
    /** Exactly 2 options ("True" / "False"), one correct. */
    TRUE_FALSE,
    /**
     * The learner writes a program (language + starter code); it is run against test cases
     * (stdin -> expected stdout). No options. Points = question points * passed tests / all tests.
     */
    CODING
}
