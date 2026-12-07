package com.revature.lms.enrolment.event;

public record EnrolmentCreatedEvent(
        Long enrolmentId,
        Long learnerId,
        Long trainerId,
        Long courseId,
        String courseTitle
) {
}
