package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/** 409: the attempt was already submitted (or expired); an attempt is submitted only once. */
public class AttemptNotInProgressException extends AssessmentException {

    public AttemptNotInProgressException(String message) {
        super(HttpStatus.CONFLICT, "ATTEMPT_NOT_IN_PROGRESS", message);
    }
}
