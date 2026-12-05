package com.revature.lms.content.service;

import org.springframework.http.HttpStatus;

/** A safe error message and status for a request that cannot be completed. */
public class ContentException extends RuntimeException {

    private final HttpStatus status;

    public ContentException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
