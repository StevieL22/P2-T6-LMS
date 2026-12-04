package com.revature.lms.assessment.exception;

import org.springframework.http.HttpStatus;

/**
 * 403: the user is logged in (so not 401) but is not allowed to do this.
 * Use the factory methods so the codes stay consistent.
 */
public class AssessmentAccessDeniedException extends AssessmentException {

    private AssessmentAccessDeniedException(String code, String message) {
        super(HttpStatus.FORBIDDEN, code, message);
    }

    /** Only the course's own trainer or an admin may manage its quizzes. */
    public static AssessmentAccessDeniedException notCourseOwner() {
        return new AssessmentAccessDeniedException("NOT_COURSE_OWNER",
                "Only the course's trainer or an admin can do this.");
    }

    /** Only learners take quizzes; trainers and admins manage them. */
    public static AssessmentAccessDeniedException learnersOnly() {
        return new AssessmentAccessDeniedException("LEARNERS_ONLY",
                "Only learners can take assessments.");
    }

    /** A learner may only see or submit their own attempts. */
    public static AssessmentAccessDeniedException notAttemptOwner() {
        return new AssessmentAccessDeniedException("NOT_ATTEMPT_OWNER",
                "This attempt belongs to another learner.");
    }

    /** Learners must have an ACTIVE enrolment in the course. */
    public static AssessmentAccessDeniedException notEnrolled() {
        return new AssessmentAccessDeniedException("NOT_ENROLLED",
                "You must be enrolled in this course.");
    }
}
