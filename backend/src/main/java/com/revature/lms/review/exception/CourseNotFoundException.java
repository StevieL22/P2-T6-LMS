package com.revature.lms.review.exception;

import org.springframework.http.HttpStatus;

/** 404 COURSE_NOT_FOUND: the course does not exist. */
public class CourseNotFoundException extends ReviewException {

    public CourseNotFoundException(Long courseId) {
        super(HttpStatus.NOT_FOUND, "COURSE_NOT_FOUND", "Course " + courseId + " was not found");
    }
}
