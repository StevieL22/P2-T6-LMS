package com.revature.lms.assessment.security;

import com.revature.lms.assessment.application.service.CurrentUser;

/**
 * "Who is calling?" - my own small interface (a gateway, like CourseGateway), so controllers don't depend on
 * how login works. Today: JwtCurrentUserProvider reads it from the JWT.
 */
public interface CurrentUserProvider {

    /** The logged-in user; throws an AuthenticationException (-> 401) if there is none. */
    CurrentUser currentUser();
}
