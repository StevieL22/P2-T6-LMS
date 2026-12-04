package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/** 409: the quiz is CLOSED, or PUBLISHED but past its due date. */
public class AssessmentNotAcceptingAttemptsException extends AssessmentException {

    public AssessmentNotAcceptingAttemptsException(String message) {
        super(HttpStatus.CONFLICT, "ASSESSMENT_NOT_ACCEPTING_ATTEMPTS", message);
    }
}
