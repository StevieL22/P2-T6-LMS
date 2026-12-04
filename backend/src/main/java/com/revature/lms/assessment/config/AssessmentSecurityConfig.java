package com.revature.lms.assessment.config;

import com.revature.lms.assessment.presentation.ApiError;
import com.revature.lms.assessment.security.AssessmentJwtDecoders;
import com.revature.lms.assessment.security.RoleClaimJwtConverter;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Optional;

/**
 * Security for the assessment endpoints ONLY (securityMatcher), so it sits next to the Identity module's chain:
 * this chain has an explicit, earlier @Order and handles my URLs; the Identity chain handles everything else.
 *
 * Login is a JWT "Bearer" token, checked the same way as the Identity module (M1): HS256 with the Base64 secret
 * app.security.jwt.secret, issuer app.security.jwt.issuer, expiry. If M1's JwtDecoder / converter beans exist
 * they are used; otherwise a private (non-bean) copy is built, so nothing here can clash with M1's beans.
 *
 * Stateless: no session and no cookie, so CSRF protection is not needed and is switched off.
 * 401 = no/invalid token. 403 = valid token but the role may not call this URL.
 * The role rules below are a first gate; the services still check ownership (e.g. NOT_COURSE_OWNER).
 */
@Configuration
@SecurityScheme(name = AssessmentSecurityConfig.BEARER_AUTH, type = SecuritySchemeType.HTTP,
        scheme = "bearer", bearerFormat = "JWT")
public class AssessmentSecurityConfig {

    /** Runs before any chain without an @Order (such as the Identity module's catch-all chain). */
    public static final int ORDER = 10;

    /** Same scheme name as the Identity module's OpenAPI config, so Swagger shows one "Authorize" button. */
    public static final String BEARER_AUTH = "bearerAuth";

    private static final String[] MANAGERS = {"TRAINER", "ADMIN"};
    private static final String LEARNER = "LEARNER";

    @Bean
    @Order(ORDER)
    public SecurityFilterChain assessmentSecurityFilterChain(
            HttpSecurity http,
            ObjectProvider<JwtDecoder> identityJwtDecoder,
            ObjectProvider<Converter<Jwt, AbstractAuthenticationToken>> identityJwtConverter,
            JsonMapper jsonMapper,
            @Value("${app.security.jwt.secret:}") String secret,
            @Value("${app.security.jwt.issuer:}") String issuer) throws Exception {

        ErrorWriter errors = new ErrorWriter(jsonMapper);

        http.securityMatcher("/api/v1/assessments/**", "/api/v1/courses/*/assessments/**", "/api/v1/attempts/**")
                .csrf(csrf -> csrf.disable())
                .cors(cors -> { })
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // taking quizzes: learners only
                        .requestMatchers(HttpMethod.POST, "/api/v1/assessments/*/attempts").hasRole(LEARNER)
                        .requestMatchers(HttpMethod.GET, "/api/v1/assessments/*/attempts/me").hasRole(LEARNER)
                        .requestMatchers(HttpMethod.POST, "/api/v1/attempts/*/submit").hasRole(LEARNER)
                        .requestMatchers(HttpMethod.POST, "/api/v1/attempts/*/questions/*/run").hasRole(LEARNER)
                        // managing quizzes: trainers and admins (the service then checks it is THEIR course)
                        .requestMatchers(HttpMethod.POST, "/api/v1/courses/*/assessments").hasAnyRole(MANAGERS)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/assessments/*").hasAnyRole(MANAGERS)
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/assessments/*/*").hasAnyRole(MANAGERS)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/assessments/*").hasAnyRole(MANAGERS)
                        .requestMatchers(HttpMethod.GET, "/api/v1/assessments/*/attempts").hasAnyRole(MANAGERS)
                        // reading a quiz, a course's list or one attempt: any logged-in user; the service decides
                        .anyRequest().authenticated())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint((request, response, ex) -> errors.unauthorized(request, response))
                        .accessDeniedHandler((request, response, ex) -> errors.forbidden(request, response)));

        Optional<JwtDecoder> decoder = Optional.ofNullable(identityJwtDecoder.getIfUnique())
                .or(() -> AssessmentJwtDecoders.fromSecret(secret, issuer));
        if (decoder.isPresent()) {
            Converter<Jwt, ? extends AbstractAuthenticationToken> converter =
                    identityJwtConverter.getIfUnique(RoleClaimJwtConverter::new);
            http.oauth2ResourceServer(oauth2 -> oauth2
                    .authenticationEntryPoint((request, response, ex) -> errors.unauthorized(request, response))
                    .jwt(jwt -> jwt.decoder(decoder.get()).jwtAuthenticationConverter(converter)));
        }
        // No decoder (no secret configured, Identity module not merged): nobody can log in, so every call is 401.
        return http.build();
    }

    /** Writes 401/403 in the same ApiError JSON the controllers use. */
    private record ErrorWriter(JsonMapper jsonMapper) {

        void unauthorized(HttpServletRequest request, HttpServletResponse response) throws IOException {
            write(response, ApiError.of(401, "UNAUTHENTICATED",
                    "Authentication is required or the token is invalid.", request));
        }

        void forbidden(HttpServletRequest request, HttpServletResponse response) throws IOException {
            write(response, ApiError.of(403, "ACCESS_DENIED", "You do not have permission to do this.", request));
        }

        private void write(HttpServletResponse response, ApiError error) throws IOException {
            response.setStatus(error.status());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            jsonMapper.writeValue(response.getOutputStream(), error);
        }
    }
}
