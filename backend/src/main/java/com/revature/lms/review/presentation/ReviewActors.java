package com.revature.lms.review.presentation;

import com.revature.lms.identity.security.LmsUserPrincipal;
import com.revature.lms.review.application.service.ReviewActor;

/** M1's principal (set by LmsJwtAuthenticationConverter) -> the review module's ReviewActor. */
final class ReviewActors {

    static ReviewActor of(LmsUserPrincipal principal) {
        return new ReviewActor(principal.userId(), principal.role());
    }

    private ReviewActors() {
    }
}
