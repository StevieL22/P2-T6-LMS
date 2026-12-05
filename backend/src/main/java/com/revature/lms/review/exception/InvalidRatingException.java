package com.revature.lms.review.exception;

import org.springframework.http.HttpStatus;

/** 400 INVALID_RATING: rating missing or outside 1-5. */
public class InvalidRatingException extends ReviewException {

    public InvalidRatingException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_RATING", "rating must be between 1 and 5");
    }
}
