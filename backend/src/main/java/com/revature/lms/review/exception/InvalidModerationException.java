package com.revature.lms.review.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Thrown when an admin sends a decision other than APPROVED or REJECTED (400). */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidModerationException extends RuntimeException {

    public InvalidModerationException(String message) {
        super(message);
    }
}
