package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/** 503: too many programs are running right now; the learner can try again in a moment. */
public class CodeRunnerBusyException extends AssessmentException {

    public CodeRunnerBusyException() {
        super(HttpStatus.SERVICE_UNAVAILABLE, "CODE_RUNNER_BUSY", "The code runner is busy. Please try again in a moment.");
    }
}
