package com.revature.lms.review.exception;

import org.springframework.http.HttpStatus;

/** 404 ENROLMENT_NOT_FOUND: the enrolment being reviewed does not exist. */
public class EnrollmentNotFoundException extends ReviewException {

    public EnrollmentNotFoundException(Long enrolmentId) {
        super(HttpStatus.NOT_FOUND, "ENROLMENT_NOT_FOUND", "Enrolment " + enrolmentId + " was not found");
    }
}
