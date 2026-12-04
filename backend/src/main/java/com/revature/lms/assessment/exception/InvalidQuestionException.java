package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/** 400: a question breaks a rule that annotations can't check (e.g. exactly one correct option). */
public class InvalidQuestionException extends AssessmentException {

    public InvalidQuestionException(String message) {
        super(HttpStatus.BAD_REQUEST, "INVALID_QUESTION", message);
    }
}
