package com.revature.lms.content.service;

import java.util.Optional;

import org.springframework.security.core.Authentication;

/** Integration boundary for the course and enrollment facts that M3 needs. */
public interface ContentAccess {

    Optional<Course> findCourse(long courseId);

    Optional<Long> findEligibleEnrollment(long courseId, long learnerId);

    /**
     * M1's converter retains the verified JWT as credentials. A standard resource
     * server exposes it as the principal instead. Both use the numeric user ID as subject.
     */
    default long userId(Authentication authentication) {
        Object principal = authentication.getPrincipal();
        Object credentials = authentication.getCredentials();
        if (principal instanceof org.springframework.security.oauth2.jwt.Jwt jwt) {
            return parseUserId(jwt.getSubject());
        }
        if (credentials instanceof org.springframework.security.oauth2.jwt.Jwt jwt) {
            return parseUserId(jwt.getSubject());
        }
        throw new ContentException(org.springframework.http.HttpStatus.FORBIDDEN, "Invalid user identity.");
    }

    private static long parseUserId(String subject) {
        try {
            long id = Long.parseLong(subject);
            if (id > 0) {
                return id;
            }
        } catch (NumberFormatException ignored) {
            // A missing or malformed subject cannot identify a course owner or learner.
        }
        throw new ContentException(org.springframework.http.HttpStatus.FORBIDDEN, "Invalid user identity.");
    }

    record Course(long ownerId, boolean published, boolean active) {
    }
}
