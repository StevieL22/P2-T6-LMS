package com.revature.lms.assessment.application.service;

import com.revature.lms.assessment.application.service.CourseGateway.CourseSummary;
import com.revature.lms.assessment.exception.AssessmentAccessDeniedException;

/**
 * Role/ownership checks shared by AssessmentService and AttemptService, written once so the two
 * can never disagree about who may do what.
 */
final class AccessRules {

    private AccessRules() {
    }

    /** Manage a course's quizzes: admins always; trainers only for their own course; learners never. */
    static void requireCanManage(CourseSummary course, CurrentUser actor) {
        boolean ownsCourse = actor.isTrainer() && course.trainerId().equals(actor.userId());
        if (!actor.isAdmin() && !ownsCourse) {
            throw AssessmentAccessDeniedException.notCourseOwner();
        }
    }

    /** Taking quizzes is for learners; trainers and admins manage them instead. */
    static void requireLearner(CurrentUser actor) {
        if (!actor.isLearner()) {
            throw AssessmentAccessDeniedException.learnersOnly();
        }
    }
}
