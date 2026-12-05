package com.revature.lms.review.exception;

import org.springframework.http.HttpStatus;

/** 409 INVALID_STATUS_TRANSITION: the review is already in the requested status. */
public class InvalidModerationException extends ReviewException {

    public InvalidModerationException(String message) {
        super(HttpStatus.CONFLICT, "INVALID_STATUS_TRANSITION", message);
    }
}
