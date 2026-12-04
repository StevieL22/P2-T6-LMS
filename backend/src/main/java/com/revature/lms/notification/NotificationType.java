package com.revature.lms.notification;

import com.revature.lms.notification.Notification.Priority;

// Same types as the frontend
public enum NotificationType {
    ENROLMENT_CREATED(Priority.MEDIUM),
    ATTEMPT_GRADED(Priority.MEDIUM),
    COURSE_PUBLISHED(Priority.LOW),
    COURSE_COMPLETED(Priority.MEDIUM),
    REVIEW_MODERATED(Priority.LOW),
    SYSTEM(Priority.MEDIUM);

    private final Priority defaultPriority;

    NotificationType(Priority defaultPriority) {
        this.defaultPriority = defaultPriority;
    }
    public Priority defaultPriority() {
        return defaultPriority;
    }
}
