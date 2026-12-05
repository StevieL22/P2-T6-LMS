package com.revature.lms.content.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/** Centralizes course ownership, publication and enrollment rules for M3. */
@Component
class ContentPermissions {

    private final ObjectProvider<ContentAccess> accessProvider;

    ContentPermissions(ObjectProvider<ContentAccess> accessProvider) {
        this.accessProvider = accessProvider;
    }

    void requireTrainer(long courseId, Authentication auth) {
        ContentAccess access = access(auth);
        ContentAccess.Course course = course(access, courseId);
        if (!canManage(auth, access, course)) {
            throw forbidden();
        }
    }

    /** Returns true for an editor view and false for a learner view. */
    boolean editorView(long courseId, Authentication auth) {
        ContentAccess access = access(auth);
        ContentAccess.Course course = course(access, courseId);
        if (canManage(auth, access, course)) {
            return true;
        }
        enrollment(access, courseId, course, auth);
        return false;
    }

    long requireEnrollment(long courseId, Authentication auth) {
        ContentAccess access = access(auth);
        return enrollment(access, courseId, course(access, courseId), auth);
    }

    private ContentAccess access(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || hasRole(auth, "ANONYMOUS")) {
            throw new ContentException(HttpStatus.UNAUTHORIZED, "Sign in to access course content.");
        }
        ContentAccess access = accessProvider.getIfAvailable();
        if (access == null) {
            throw new ContentException(HttpStatus.SERVICE_UNAVAILABLE, "Course access integration is unavailable.");
        }
        return access;
    }

    private ContentAccess.Course course(ContentAccess access, long courseId) {
        return access.findCourse(courseId).filter(ContentAccess.Course::active)
                .orElseThrow(() -> new ContentException(HttpStatus.NOT_FOUND, "Course not found."));
    }

    private boolean canManage(Authentication auth, ContentAccess access, ContentAccess.Course course) {
        return hasRole(auth, "ADMIN") || (hasRole(auth, "TRAINER") && course.ownerId() == access.userId(auth));
    }

    private long enrollment(ContentAccess access, long courseId, ContentAccess.Course course, Authentication auth) {
        if (!hasRole(auth, "LEARNER") || !course.published()) {
            throw forbidden();
        }
        return access.findEligibleEnrollment(courseId, access.userId(auth)).orElseThrow(this::forbidden);
    }

    private boolean hasRole(Authentication auth, String role) {
        return auth.getAuthorities().stream().anyMatch(authority -> authority.getAuthority().equals("ROLE_" + role));
    }

    private ContentException forbidden() {
        return new ContentException(HttpStatus.FORBIDDEN, "You do not have access to this course.");
    }
}
