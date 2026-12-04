package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/** 400: an answer points to a question or option that doesn't belong, or a question is answered twice. */
public class InvalidAnswerException extends AssessmentException {

    public InvalidAnswerException(String message) {
        super(HttpStatus.BAD_REQUEST, "INVALID_ANSWER", message);
    }
}
