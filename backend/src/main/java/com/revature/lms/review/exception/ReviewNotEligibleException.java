package com.revature.lms.review.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Thrown when the learner does not own the enrolment or has not completed the course (403). */
@ResponseStatus(HttpStatus.FORBIDDEN)
public class ReviewNotEligibleException extends RuntimeException {

    public ReviewNotEligibleException(String message) {
        super(message);
    }
}
