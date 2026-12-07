package com.revature.lms.enrolment.event;

public record CourseCompletedEvent(Long learnerId, Long courseId, String courseTitle) {
}
