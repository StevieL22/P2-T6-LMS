package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/**
 * 409: another request started an attempt at the same moment (e.g. two browser tabs) and the database's
 * unique rules rejected this one. Trying again resumes the attempt that won.
 */
public class AttemptConflictException extends AssessmentException {

    public AttemptConflictException() {
        super(HttpStatus.CONFLICT, "ATTEMPT_CONFLICT",
                "Another attempt was started at the same time. Please try again.");
    }
}
