package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/** 409: the learner has used all their attempts for this quiz. */
public class MaxAttemptsReachedException extends AssessmentException {

    public MaxAttemptsReachedException(long maxAttempts) {
        super(HttpStatus.CONFLICT, "MAX_ATTEMPTS_REACHED",
                "You have used all " + maxAttempts + " attempt(s) for this assessment.");
    }
}
