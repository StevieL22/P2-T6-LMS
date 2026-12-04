package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/** 503: running code is switched off on this server (assessment.coding.enabled is not true). */
public class CodingDisabledException extends AssessmentException {

    public CodingDisabledException() {
        super(HttpStatus.SERVICE_UNAVAILABLE, "CODING_DISABLED", "Running code is not enabled on this server.");
    }
}
