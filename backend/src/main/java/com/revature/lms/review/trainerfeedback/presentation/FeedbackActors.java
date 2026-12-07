package com.revature.lms.review.trainerfeedback.presentation;

import com.revature.lms.identity.security.LmsUserPrincipal;
import com.revature.lms.review.application.service.ReviewActor;

/** M1's principal (sub claim + current DB role) -> the review module's ReviewActor. */
final class FeedbackActors {

    static ReviewActor of(LmsUserPrincipal principal) {
        return new ReviewActor(principal.userId(), principal.role());
    }

    private FeedbackActors() {
    }
}
