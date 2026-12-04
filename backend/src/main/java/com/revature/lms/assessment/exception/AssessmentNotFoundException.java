package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/** 404: the quiz does not exist, was soft-deleted, or (for learners) is not published. */
public class AssessmentNotFoundException extends AssessmentException {

    public AssessmentNotFoundException(Long assessmentId) {
        super(HttpStatus.NOT_FOUND, "ASSESSMENT_NOT_FOUND", "Assessment " + assessmentId + " was not found.");
    }
}
