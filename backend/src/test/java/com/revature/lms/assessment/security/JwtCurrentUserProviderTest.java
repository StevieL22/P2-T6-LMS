package com.revature.lms.assessment.security;

import com.revature.lms.assessment.application.service.CurrentUser;
import com.revature.lms.assessment.domain.enums.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Turns "who is logged in" (Spring Security) into my CurrentUser(userId, role).
 * It must work both with Spring's standard JWT login and with the Identity module's (M1) login, which puts
 * its own principal object in the token and the JWT in the credentials, with the role from the database.
 */
class JwtCurrentUserProviderTest {

    private final JwtCurrentUserProvider provider = new JwtCurrentUserProvider();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void standardJwtLoginGivesUserIdFromSubAndRoleFromTheAuthority() {
        login(new JwtAuthenticationToken(jwt("7", "LEARNER"), List.of(new SimpleGrantedAuthority("ROLE_LEARNER"))));

        assertThat(provider.currentUser()).isEqualTo(new CurrentUser(7L, UserRole.LEARNER));
    }

    @Test
    void identityModuleLoginIsReadFromTheJwtInTheCredentials() {
        // M1: principal = its own LmsUserPrincipal record, credentials = the Jwt, authority = ROLE_<role from the DB>.
        Object m1Principal = new Object();
        login(UsernamePasswordAuthenticationToken.authenticated(m1Principal, jwt("5", "TRAINER"),
                List.of(new SimpleGrantedAuthority("ROLE_TRAINER"))));

        assertThat(provider.currentUser()).isEqualTo(new CurrentUser(5L, UserRole.TRAINER));
    }

    @Test
    void theRoleAuthorityWinsOverAStaleRoleClaim() {
        // The token still says LEARNER, but M1 looked up the CURRENT role in the database: ADMIN.
        login(UsernamePasswordAuthenticationToken.authenticated(new Object(), jwt("5", "LEARNER"),
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));

        assertThat(provider.currentUser().role()).isEqualTo(UserRole.ADMIN);
    }

    @Test
    void withoutARoleAuthorityTheRoleClaimIsUsed() {
        login(new JwtAuthenticationToken(jwt("1", "ADMIN"), List.of()));

        assertThat(provider.currentUser()).isEqualTo(new CurrentUser(1L, UserRole.ADMIN));
    }

    @Test
    void nobodyLoggedInIsAnAuthenticationError() {
        assertThatThrownBy(provider::currentUser).isInstanceOf(AuthenticationException.class);
    }

    @Test
    void anonymousUserIsAnAuthenticationError() {
        login(new AnonymousAuthenticationToken("key", "anonymous", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertThatThrownBy(provider::currentUser).isInstanceOf(AuthenticationException.class);
    }

    @Test
    void loginWithoutAJwtIsAnAuthenticationError() {
        login(UsernamePasswordAuthenticationToken.authenticated("someone", "password",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));

        assertThatThrownBy(provider::currentUser).isInstanceOf(AuthenticationException.class);
    }

    private static void login(Authentication authentication) {
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private static Jwt jwt(String subject, String role) {
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(subject)
                .claim("role", role)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
    }
}
