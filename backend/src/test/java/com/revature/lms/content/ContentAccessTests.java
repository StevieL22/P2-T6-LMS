package com.revature.lms.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Optional;

import com.revature.lms.content.service.ContentAccess;
import com.revature.lms.content.service.ContentException;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class ContentAccessTests {

    private final ContentAccess access = new ContentAccess() {
        @Override
        public Optional<Course> findCourse(long courseId) {
            return Optional.empty();
        }

        @Override
        public Optional<Long> findEligibleEnrollment(long courseId, long learnerId) {
            return Optional.empty();
        }
    };

    @Test
    void usesSubjectOfJwtAlreadyVerifiedBySpringSecurity() {
        Jwt token = token("42");
        assertThat(access.userId(new JwtAuthenticationToken(token))).isEqualTo(42L);
        assertThat(access.userId(UsernamePasswordAuthenticationToken.authenticated("M1 principal", token, List.of())))
                .isEqualTo(42L);
    }

    @Test
    void rejectsUnusableIdentity() {
        assertThatThrownBy(() -> access.userId(new JwtAuthenticationToken(token("nonnumeric"))))
                .isInstanceOfSatisfying(ContentException.class, error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> access.userId(new JwtAuthenticationToken(token("0"))))
                .isInstanceOf(ContentException.class);
        assertThatThrownBy(() -> access.userId(UsernamePasswordAuthenticationToken.authenticated("42", "", List.of())))
                .isInstanceOf(ContentException.class);
    }

    private Jwt token(String subject) {
        return Jwt.withTokenValue("test-token").header("alg", "HS256").subject(subject).build();
    }
}
