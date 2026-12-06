package com.revature.lms.review.trainerfeedback.exception;

import com.revature.lms.review.exception.ReviewException;
import org.springframework.http.HttpStatus;

/** 409 DUPLICATE_FEEDBACK: a learner answers a request only once. */
public class DuplicateFeedbackException extends ReviewException {

    public DuplicateFeedbackException() {
        super(HttpStatus.CONFLICT, "DUPLICATE_FEEDBACK", "You have already answered this feedback request.");
    }
}
