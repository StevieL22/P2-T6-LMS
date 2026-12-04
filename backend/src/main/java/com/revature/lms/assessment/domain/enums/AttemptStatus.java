package com.revature.lms.assessment.domain.enums;

/**
 * Status of an attempt. An attempt is created and graded in one request, so the only status
 * today is SUBMITTED. Kept as an enum so a future "IN_PROGRESS" (e.g. timed quizzes) is easy to add.
 */
public enum AttemptStatus {
    SUBMITTED
}
