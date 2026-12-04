package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/** 404: the course does not exist or is no longer active. */
public class CourseNotFoundException extends AssessmentException {

    public CourseNotFoundException(Long courseId) {
        super(HttpStatus.NOT_FOUND, "COURSE_NOT_FOUND", "Course " + courseId + " was not found.");
    }
}
