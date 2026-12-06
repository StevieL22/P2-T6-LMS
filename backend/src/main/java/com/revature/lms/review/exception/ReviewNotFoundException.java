package com.revature.lms.review.exception;

import org.springframework.http.HttpStatus;

/** 404 REVIEW_NOT_FOUND: the review does not exist or was deleted. */
public class ReviewNotFoundException extends ReviewException {

    public ReviewNotFoundException(Long reviewId) {
        super(HttpStatus.NOT_FOUND, "REVIEW_NOT_FOUND", "Review " + reviewId + " was not found");
    }
}
