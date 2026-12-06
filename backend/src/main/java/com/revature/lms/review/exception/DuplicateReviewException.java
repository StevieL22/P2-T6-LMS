package com.revature.lms.review.exception;

import org.springframework.http.HttpStatus;

/** 409 DUPLICATE_REVIEW: this enrolment already has a review (one review per enrolment). */
public class DuplicateReviewException extends ReviewException {

    public DuplicateReviewException() {
        super(HttpStatus.CONFLICT, "DUPLICATE_REVIEW", "You have already reviewed this course. Edit your existing review instead.");
    }
}
