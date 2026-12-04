package com.revature.lms.assessment.application.service;

import java.util.Optional;

/**
 * What the assessment module needs to know about a course, without depending on the course
 * module's classes. My implementation is repository/JdbcCourseGateway (plain SQL on monolith.course).
 */
public interface CourseGateway {

    /** The course if it exists and is active (not soft-deleted); otherwise empty. */
    Optional<CourseSummary> findCourse(Long courseId);

    /** The few course facts assessments need: who owns it (its trainer) and its name. */
    record CourseSummary(Long id, Long trainerId, String name) {
    }
}
