package com.revature.lms.review.trainerfeedback.exception;

import com.revature.lms.review.exception.ReviewException;
import org.springframework.http.HttpStatus;

/** 409 FEEDBACK_REQUEST_ALREADY_OPEN: only one open request per course. */
public class FeedbackRequestAlreadyOpenException extends ReviewException {

    public FeedbackRequestAlreadyOpenException() {
        super(HttpStatus.CONFLICT, "FEEDBACK_REQUEST_ALREADY_OPEN",
                "This course already has an open feedback request. Close it before asking again.");
    }
}
