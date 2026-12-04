package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/** 409: the request is valid, but not allowed in the quiz's current status (e.g. publish twice). */
public class InvalidStatusTransitionException extends AssessmentException {

    public InvalidStatusTransitionException(String message) {
        super(HttpStatus.CONFLICT, "INVALID_STATUS_TRANSITION", message);
    }
}
