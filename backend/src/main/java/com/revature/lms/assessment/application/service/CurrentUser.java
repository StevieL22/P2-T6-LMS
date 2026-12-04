package com.revature.lms.assessment.application.service;

import com.revature.lms.assessment.domain.enums.UserRole;

/**
 * Who is making the request. The controller builds this from the JWT and passes it to the
 * service, so the service's rules can be unit-tested by simply passing a LEARNER or an ADMIN.
 */
public record CurrentUser(Long userId, UserRole role) {

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public boolean isTrainer() {
        return role == UserRole.TRAINER;
    }

    public boolean isLearner() {
        return role == UserRole.LEARNER;
    }
}
