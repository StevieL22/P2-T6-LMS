package com.revature.lms.identity.security;

import com.revature.lms.identity.application.service.UserRoleService;
import com.revature.lms.identity.domain.entity.User;
import com.revature.lms.identity.domain.enums.RoleName;
import com.revature.lms.identity.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LmsJwtAuthenticationConverterTest {

    private UserRepository userRepository;
    private UserRoleService userRoleService;
    private LmsJwtAuthenticationConverter converter;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        userRoleService = mock(UserRoleService.class);

        converter = new LmsJwtAuthenticationConverter(
                userRepository,
                userRoleService
        );
    }

    @Test
    void shouldConvertValidLearnerJwt() {
        mockActiveUser(42L, "learner@example.com", RoleName.LEARNER);

        Jwt jwt = createJwt("42", "learner@example.com", "LEARNER");

        AbstractAuthenticationToken authentication =
                converter.convert(jwt);

        LmsUserPrincipal principal =
                assertInstanceOf(
                        LmsUserPrincipal.class,
                        authentication.getPrincipal()
                );

        assertEquals(42L, principal.userId());
        assertEquals("learner@example.com", principal.email());
        assertEquals(RoleName.LEARNER, principal.role());
        assertTrue(authentication.getAuthorities().contains(
                new SimpleGrantedAuthority("ROLE_LEARNER")
        ));
        assertTrue(authentication.isAuthenticated());
    }

    @Test
    void shouldConvertAdminRole() {
        mockActiveUser(1L, "admin@example.com", RoleName.ADMIN);

        Jwt jwt = createJwt("1", "admin@example.com", "ADMIN");

        AbstractAuthenticationToken authentication =
                converter.convert(jwt);

        LmsUserPrincipal principal =
                (LmsUserPrincipal) authentication.getPrincipal();

        assertEquals(RoleName.ADMIN, principal.role());
        assertTrue(authentication.getAuthorities().contains(
                new SimpleGrantedAuthority("ROLE_ADMIN")
        ));
    }

    @Test
    void shouldConvertTrainerRole() {
        mockActiveUser(2L, "trainer@example.com", RoleName.TRAINER);

        Jwt jwt = createJwt("2", "trainer@example.com", "TRAINER");

        AbstractAuthenticationToken authentication =
                converter.convert(jwt);

        LmsUserPrincipal principal =
                (LmsUserPrincipal) authentication.getPrincipal();

        assertEquals(RoleName.TRAINER, principal.role());
        assertTrue(authentication.getAuthorities().contains(
                new SimpleGrantedAuthority("ROLE_TRAINER")
        ));
    }

    @Test
    void shouldUseDatabaseRoleInsteadOfJwtRoleClaim() {
        mockActiveUser(42L, "learner@example.com", RoleName.LEARNER);

        Jwt jwt = createJwt("42", "learner@example.com", "ADMIN");

        AbstractAuthenticationToken authentication =
                converter.convert(jwt);

        LmsUserPrincipal principal =
                (LmsUserPrincipal) authentication.getPrincipal();

        assertEquals(RoleName.LEARNER, principal.role());
        assertTrue(authentication.getAuthorities().contains(
                new SimpleGrantedAuthority("ROLE_LEARNER")
        ));
        assertFalse(authentication.getAuthorities().contains(
                new SimpleGrantedAuthority("ROLE_ADMIN")
        ));
    }

    @Test
    void shouldRejectInvalidUserId() {
        Jwt jwt = createJwt("invalid-id", "user@example.com", "LEARNER");

        assertThrows(JwtException.class, () -> converter.convert(jwt));

        verifyNoInteractions(userRepository, userRoleService);
    }

    @Test
    void shouldRejectMissingUser() {
        when(userRepository.findById(42L)).thenReturn(Optional.empty());

        Jwt jwt = createJwt("42", "user@example.com", "LEARNER");

        assertThrows(
                OAuth2AuthenticationException.class,
                () -> converter.convert(jwt)
        );
    }

    @Test
    void shouldRejectInactiveUser() {
        User user = mock(User.class);

        when(user.getActive()).thenReturn(false);
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));

        Jwt jwt = createJwt("42", "user@example.com", "LEARNER");

        assertThrows(
                OAuth2AuthenticationException.class,
                () -> converter.convert(jwt)
        );

        verifyNoInteractions(userRoleService);
    }

    private void mockActiveUser(Long userId, String email, RoleName role) {
        User user = mock(User.class);

        when(user.getUserId()).thenReturn(userId);
        when(user.getEmail()).thenReturn(email);
        when(user.getActive()).thenReturn(true);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRoleService.getRoleForUser(userId)).thenReturn(role);
    }

    private Jwt createJwt(String subject, String email, String role) {
        Instant now = Instant.now();

        Jwt.Builder builder = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject(subject)
                .claim("role", role)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(900));

        if (email != null) {
            builder.claim("email", email);
        }

        return builder.build();
    }
}

