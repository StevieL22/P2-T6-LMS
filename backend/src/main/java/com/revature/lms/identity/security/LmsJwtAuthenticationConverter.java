package com.revature.lms.identity.security;

import com.revature.lms.identity.application.service.UserRoleService;
import com.revature.lms.identity.domain.entity.User;
import com.revature.lms.identity.domain.enums.RoleName;
import com.revature.lms.identity.repository.UserRepository;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.context.annotation.Profile;

import java.util.List;

@Component
@Profile("!m3-demo")
public class LmsJwtAuthenticationConverter implements
        Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository userRepository;
    private final UserRoleService userRoleService;

    public LmsJwtAuthenticationConverter(
            UserRepository userRepository,
            UserRoleService userRoleService
    ) {
        this.userRepository = userRepository;
        this.userRoleService = userRoleService;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        String subject = jwt.getSubject();

        if (subject == null || subject.isBlank()) {
            throw new JwtException("JWT is missing the user ID.");
        }

        Long userId;

        try {
            userId = Long.valueOf(subject);
        } catch (NumberFormatException exception) {
            throw new JwtException("JWT subject must be a valid user ID.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> invalidToken(
                        "The account associated with this token no longer exists."
                ));

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw invalidToken(
                    "The account associated with this token is inactive."
            );
        }

        // Always use the current database role, not the potentially stale JWT role.
        RoleName role = userRoleService.getRoleForUser(userId);

        LmsUserPrincipal principal = new LmsUserPrincipal(
                user.getUserId(),
                user.getEmail(),
                role
        );

        SimpleGrantedAuthority authority =
                new SimpleGrantedAuthority("ROLE_" + role.name());

        return UsernamePasswordAuthenticationToken.authenticated(
                principal,
                jwt,
                List.of(authority)
        );
    }

    private OAuth2AuthenticationException invalidToken(String description) {
        return new OAuth2AuthenticationException(
                new OAuth2Error("invalid_token", description, null)
        );
    }
}
