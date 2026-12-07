package com.revature.lms.content.event;

public record CourseProgressChangedEvent(Long courseId, Long enrolmentId) {
}
