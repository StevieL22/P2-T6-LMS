package com.revature.lms.review.trainerfeedback.exception;

import com.revature.lms.review.exception.ReviewException;
import org.springframework.http.HttpStatus;

/** 404 FEEDBACK_REQUEST_NOT_FOUND. */
public class FeedbackRequestNotFoundException extends ReviewException {

    public FeedbackRequestNotFoundException(Long requestId) {
        super(HttpStatus.NOT_FOUND, "FEEDBACK_REQUEST_NOT_FOUND", "Feedback request " + requestId + " was not found");
    }
}
