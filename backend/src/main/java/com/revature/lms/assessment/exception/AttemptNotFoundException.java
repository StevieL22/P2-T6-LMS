package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/** 404: no attempt with this id. */
public class AttemptNotFoundException extends AssessmentException {

    public AttemptNotFoundException(Long attemptId) {
        super(HttpStatus.NOT_FOUND, "ATTEMPT_NOT_FOUND", "Attempt " + attemptId + " was not found.");
    }
}
