package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/**
 * 409: the time limit ran out before the submission arrived. The attempt is marked EXPIRED and still
 * counts as used (AttemptService.submit has noRollbackFor this exception, so that change is saved).
 */
public class AttemptExpiredException extends AssessmentException {

    public AttemptExpiredException() {
        super(HttpStatus.CONFLICT, "ATTEMPT_TIME_EXPIRED", "The time limit for this attempt has passed.");
    }
}
