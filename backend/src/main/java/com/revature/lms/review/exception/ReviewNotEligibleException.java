package com.revature.lms.review.exception;

import org.springframework.http.HttpStatus;

/** 403: the learner may not review this enrolment (NOT_ENROLMENT_OWNER or ENROLMENT_NOT_COMPLETED). */
public class ReviewNotEligibleException extends ReviewException {

    public ReviewNotEligibleException(String code, String message) {
        super(HttpStatus.FORBIDDEN, code, message);
    }
}
