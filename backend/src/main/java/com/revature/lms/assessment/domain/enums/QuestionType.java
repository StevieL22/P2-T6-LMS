package com.revature.lms.assessment.domain.enums;

/** Supported question types. Both have exactly one correct option. */
public enum QuestionType {
    /** 2 to 6 options, one correct. */
    SINGLE_CHOICE,
    /** Exactly 2 options ("True" / "False"), one correct. */
    TRUE_FALSE
}
