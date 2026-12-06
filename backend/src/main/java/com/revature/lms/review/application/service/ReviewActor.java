package com.revature.lms.review.application.service;

import com.revature.lms.identity.domain.enums.RoleName;

/**
 * Who is calling: the user id and role from M1's LmsUserPrincipal (sub claim + current DB role).
 * Services take this instead of Spring Security types, so they are easy to unit test.
 */
public record ReviewActor(Long userId, RoleName role) {

    public boolean isAdmin() {
        return role == RoleName.ADMIN;
    }

    public boolean isTrainer() {
        return role == RoleName.TRAINER;
    }

    public boolean isLearner() {
        return role == RoleName.LEARNER;
    }
}
