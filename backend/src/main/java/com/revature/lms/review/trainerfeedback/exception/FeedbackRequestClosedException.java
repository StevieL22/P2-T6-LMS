package com.revature.lms.review.trainerfeedback.exception;

import com.revature.lms.review.exception.ReviewException;
import org.springframework.http.HttpStatus;

/** 409 FEEDBACK_REQUEST_CLOSED: closed early or its close date passed. */
public class FeedbackRequestClosedException extends ReviewException {

    public FeedbackRequestClosedException() {
        super(HttpStatus.CONFLICT, "FEEDBACK_REQUEST_CLOSED", "This feedback request is closed.");
    }
}
