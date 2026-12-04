package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/** 400: a quiz setting breaks a rule annotations can't check (e.g. a due date in the past). */
public class InvalidSettingsException extends AssessmentException {

    public InvalidSettingsException(String message) {
        super(HttpStatus.BAD_REQUEST, "INVALID_SETTINGS", message);
    }
}
