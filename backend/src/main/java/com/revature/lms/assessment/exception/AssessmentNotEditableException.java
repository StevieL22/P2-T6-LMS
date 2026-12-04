package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/** 409: this part of the quiz can't be changed in its current status (e.g. questions after publishing). */
public class AssessmentNotEditableException extends AssessmentException {

    public AssessmentNotEditableException(String message) {
        super(HttpStatus.CONFLICT, "ASSESSMENT_NOT_EDITABLE", message);
    }
}
