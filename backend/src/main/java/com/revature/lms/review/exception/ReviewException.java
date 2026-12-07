package com.revature.lms.review.exception;

import org.springframework.http.HttpStatus;

/**
 * Base class of every review error. It carries the HTTP status and a stable machine-readable code
 * (for example DUPLICATE_REVIEW), so ReviewExceptionHandler can build one error format for all of them.
 */
public class ReviewException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ReviewException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
