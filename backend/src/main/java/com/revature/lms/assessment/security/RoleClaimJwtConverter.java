package com.revature.lms.assessment.security;

import com.revature.lms.assessment.domain.enums.UserRole;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;

/**
 * Turns a checked JWT into a login when the Identity module's converter is not there (before M1 merges):
 * "sub" must be a user id and "role" one of ADMIN / TRAINER / LEARNER, else the token is rejected (401).
 * Deliberately NOT a Spring bean, so it can never clash with the Identity module's converter.
 */
public class RoleClaimJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    public static final String ROLE_CLAIM = "role";

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        try {
            JwtCurrentUserProvider.parseUserId(jwt.getSubject());
        } catch (RuntimeException notAnId) {
            throw new InvalidBearerTokenException("The token's subject is not a user id.");
        }
        UserRole role = JwtCurrentUserProvider.parseRole(jwt.getClaimAsString(ROLE_CLAIM))
                .orElseThrow(() -> new InvalidBearerTokenException("The token has no valid role."));
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + role.name())), jwt.getSubject());
    }
}
