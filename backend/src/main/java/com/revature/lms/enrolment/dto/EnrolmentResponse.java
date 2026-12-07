package com.revature.lms.enrolment.dto;

import com.revature.lms.enrolment.domain.Enrolment;
import com.revature.lms.enrolment.domain.EnrolmentStatus;
import com.revature.lms.course.domain.Course;
import com.revature.lms.course.domain.CourseStatus;

import java.time.OffsetDateTime;

public record EnrolmentResponse(
        Long id,
        Long learnerId,
        Long courseId,
        String courseTitle,
        String courseDescription,
        CourseStatus courseStatus,
        EnrolmentStatus status,
        OffsetDateTime enrolledAt,
        OffsetDateTime completedAt
) {
    public static EnrolmentResponse from(Enrolment enrolment, Course course) {
        return new EnrolmentResponse(enrolment.getId(), enrolment.getUserId(), enrolment.getCourseId(),
                course.getCourseName(), course.getDescription(), course.getStatus(),
                enrolment.getStatus(), enrolment.getEnrolledAt(), enrolment.getCompletedAt());
    }
}
