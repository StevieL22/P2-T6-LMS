package com.revature.lms.review.security;

import com.revature.lms.identity.security.LmsJwtAuthenticationConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security for the review URLs ONLY (securityMatcher), placed before M1's catch-all chain (@Order 20;
 * M1's chain has no order = last). Re-uses M1's beans from develop: the JwtDecoder (HS256, issuer check)
 * and LmsJwtAuthenticationConverter (sub = user id, current role from the database). It defines no
 * JwtDecoder / CORS / OpenAPI / PasswordEncoder bean, so nothing can clash with another module.
 *
 * Role rules (the services check them again):
 *   public:  GET course reviews and rating summary
 *   LEARNER: write review, my reviews, my reviewable enrolments, edit own review
 *   LEARNER or ADMIN: delete review (owner / any)
 *   ADMIN:   moderation queue, stats, approve, reject
 *   TRAINER or ADMIN: trainer feedback views (course reviews)
 * Private trainer feedback (/api/v1/trainer-feedback/..., one area per role):
 *   TRAINER: /trainer/**   LEARNER: /learner/**   ADMIN: /admin/** (read-only)
 */
@Configuration
public class ReviewSecurityConfig {

    public static final int ORDER = 20;

    public static final String[] REVIEW_PATHS = {
            "/api/v1/reviews", "/api/v1/reviews/**",
            "/api/v1/enrolments/*/reviews",
            "/api/v1/courses/*/reviews",
            "/api/v1/courses/*/rating-summary",
            "/api/v1/trainer-feedback/**"
    };

    @Bean
    @Order(ORDER)
    public SecurityFilterChain reviewSecurityFilterChain(HttpSecurity http,
                                                         LmsJwtAuthenticationConverter jwtConverter,
                                                         ReviewSecurityErrorWriter errors) throws Exception {
        http
                .securityMatcher(REVIEW_PATHS)
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/api/v1/courses/*/reviews", "/api/v1/courses/*/rating-summary")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/enrolments/*/reviews").hasRole("LEARNER")
                        .requestMatchers("/api/v1/reviews/me", "/api/v1/reviews/me/**", "/api/v1/reviews/eligible").hasRole("LEARNER")
                        .requestMatchers("/api/v1/reviews/moderation", "/api/v1/reviews/moderation/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/reviews/*/approve", "/api/v1/reviews/*/reject")
                        .hasRole("ADMIN")
                        .requestMatchers("/api/v1/reviews/trainer/**").hasAnyRole("TRAINER", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/reviews/*").hasRole("LEARNER")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/reviews/*").hasAnyRole("LEARNER", "ADMIN")
                        .requestMatchers("/api/v1/trainer-feedback/trainer/**").hasRole("TRAINER")
                        .requestMatchers("/api/v1/trainer-feedback/learner/**").hasRole("LEARNER")
                        .requestMatchers("/api/v1/trainer-feedback/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter))
                        .authenticationEntryPoint(errors::unauthorized)
                        .accessDeniedHandler(errors::forbidden))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(errors::unauthorized)
                        .accessDeniedHandler(errors::forbidden));
        return http.build();
    }
}
