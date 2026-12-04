package com.revature.lms.assessment.security;

import com.revature.lms.assessment.application.service.CurrentUser;
import com.revature.lms.assessment.domain.enums.UserRole;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Reads the logged-in user from Spring Security.
 *  - user id = the JWT's "sub" (subject).
 *  - role    = the ROLE_ authority if there is one (the Identity module sets it from the DATABASE, so a role
 *              changed after login is respected), otherwise the token's "role" claim.
 * Works with Spring's standard JWT login (Jwt is the principal) and with the Identity module's login
 * (its own principal object; the Jwt is in the credentials).
 */
@Component
public class JwtCurrentUserProvider implements CurrentUserProvider {

    private static final String ROLE_PREFIX = "ROLE_";

    @Override
    public CurrentUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new AuthenticationCredentialsNotFoundException("Nobody is logged in.");
        }
        Jwt jwt = findJwt(authentication)
                .orElseThrow(() -> new BadCredentialsException("The login does not carry a JWT."));
        UserRole role = roleFromAuthorities(authentication)
                .or(() -> parseRole(jwt.getClaimAsString(RoleClaimJwtConverter.ROLE_CLAIM)))
                .orElseThrow(() -> new BadCredentialsException("The token has no valid role."));
        return new CurrentUser(parseUserId(jwt.getSubject()), role);
    }

    private static Optional<Jwt> findJwt(Authentication authentication) {
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            return Optional.of(jwt);
        }
        if (authentication.getCredentials() instanceof Jwt jwt) {
            return Optional.of(jwt);
        }
        return Optional.empty();
    }

    private static Optional<UserRole> roleFromAuthorities(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority != null && authority.startsWith(ROLE_PREFIX))
                .map(authority -> parseRole(authority.substring(ROLE_PREFIX.length())))
                .flatMap(Optional::stream)
                .findFirst();
    }

    static Optional<UserRole> parseRole(String value) {
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UserRole.valueOf(value));
        } catch (IllegalArgumentException unknownRole) {
            return Optional.empty();
        }
    }

    static Long parseUserId(String subject) {
        try {
            return Long.valueOf(subject);
        } catch (NumberFormatException | NullPointerException notAnId) {
            throw new BadCredentialsException("The token's subject is not a user id.");
        }
    }
}
