package com.revature.lms.assessment.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Parent of every assessment error. Each error carries its HTTP status and a short machine-readable
 * code (e.g. 403 + "NOT_ENROLLED"), so one @ControllerAdvice handler can turn any of them into the
 * standard error JSON.
 */
@Getter
public abstract class AssessmentException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected AssessmentException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }
}
