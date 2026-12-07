package com.revature.lms.review.exception;

import org.springframework.http.HttpStatus;

/** 403: the user may not do this (ROLE_NOT_ALLOWED, NOT_REVIEW_OWNER, NOT_COURSE_TRAINER). */
public class ReviewAccessDeniedException extends ReviewException {

    public ReviewAccessDeniedException(String code, String message) {
        super(HttpStatus.FORBIDDEN, code, message);
    }
}
