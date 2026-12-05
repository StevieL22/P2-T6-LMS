package com.revature.lms.review.exception;

import org.springframework.http.HttpStatus;

/** 400: a bad value (INVALID_COMMENT, INVALID_REASON, INVALID_SORT, INVALID_PAGE, INVALID_STATUS). */
public class InvalidReviewRequestException extends ReviewException {

    public InvalidReviewRequestException(String code, String message) {
        super(HttpStatus.BAD_REQUEST, code, message);
    }
}
