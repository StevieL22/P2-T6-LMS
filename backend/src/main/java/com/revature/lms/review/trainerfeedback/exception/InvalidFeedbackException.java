package com.revature.lms.review.trainerfeedback.exception;

import com.revature.lms.review.exception.ReviewException;
import org.springframework.http.HttpStatus;

/** 400 with a specific code (INVALID_CLOSE_DATE, INVALID_RATING, COMMENT_TOO_LONG, INVALID_DATE_RANGE). */
public class InvalidFeedbackException extends ReviewException {

    public InvalidFeedbackException(String code, String message) {
        super(HttpStatus.BAD_REQUEST, code, message);
    }
}
