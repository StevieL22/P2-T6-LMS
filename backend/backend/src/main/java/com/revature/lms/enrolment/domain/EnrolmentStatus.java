package com.revature.lms.enrolment.domain;

/** Lifecycle of a learner's enrolment on a course. Stored as a string in enrolment.status. */
public enum EnrolmentStatus {
    /** Learner is enrolled and can study content and take assessments. */
    ACTIVE,
    /** Learner has completed the course. Makes them eligible to review it (M5). */
    COMPLETED,
    /** Enrolment was withdrawn. Content and assessments are no longer accessible. */
    CANCELLED
}
