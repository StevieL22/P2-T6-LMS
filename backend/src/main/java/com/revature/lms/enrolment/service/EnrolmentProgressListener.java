package com.revature.lms.enrolment.service;

import com.revature.lms.content.event.CourseCurriculumChangedEvent;
import com.revature.lms.content.event.CourseProgressChangedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class EnrolmentProgressListener {

    private final EnrolmentService enrolments;

    public EnrolmentProgressListener(EnrolmentService enrolments) {
        this.enrolments = enrolments;
    }

    @EventListener
    public void onProgressChanged(CourseProgressChangedEvent event) {
        enrolments.completeForProgressChange(event.enrolmentId());
    }

    @EventListener
    public void onCurriculumChanged(CourseCurriculumChangedEvent event) {
        enrolments.completeActiveForCourse(event.courseId());
    }
}
