package com.revature.lms.content.demo;

import java.net.InetAddress;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.server.ConfigurableWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/** Isolated local accounts for a standalone demo while M1 integration is pending. */
@Configuration(proxyBeanMethods = false)
@Profile("dev & m3-demo & !prod & !stage")
class DemoContentSecurity {

    @Bean
    WebServerFactoryCustomizer<ConfigurableWebServerFactory> m3DemoLoopback() {
        return server -> server.setAddress(InetAddress.getLoopbackAddress());
    }

    // A scoped chain makes Boot's default chain back off. Keep other routes closed in the standalone demo.
    @Bean
    @Order(org.springframework.core.Ordered.LOWEST_PRECEDENCE)
    SecurityFilterChain m3DemoFallback(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(auth -> auth.anyRequest().denyAll()).build();
    }

    @Bean
    @Order(10)
    SecurityFilterChain m3DemoSecurity(HttpSecurity http,
                                      @Value("${M3_DEMO_TRAINER_PASSWORD}") String trainerPassword,
                                      @Value("${M3_DEMO_LEARNER_PASSWORD}") String learnerPassword) throws Exception {
        if (trainerPassword.isBlank() || learnerPassword.isBlank() || trainerPassword.equals(learnerPassword)) {
            throw new IllegalArgumentException("Set distinct passwords for the two local M3 demonstration accounts.");
        }
        var encoder = new BCryptPasswordEncoder();
        var users = new InMemoryUserDetailsManager(
                User.withUsername("m3-trainer").password(encoder.encode(trainerPassword)).roles("TRAINER").build(),
                User.withUsername("m3-learner").password(encoder.encode(learnerPassword)).roles("LEARNER").build());
        var provider = new org.springframework.security.authentication.dao.DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(encoder);

        var cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of("http://localhost:3000", "http://127.0.0.1:3000"));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        var unauthorized = new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);

        return http.securityMatcher("/api/v1/courses/*/content", "/api/v1/courses/*/content/**",
                        "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**","/actuator/health")
                .authenticationProvider(provider)
                .cors(config -> config.configurationSource(source))
                .csrf(csrf -> csrf.ignoringRequestMatchers("/api/v1/courses/*/content/**"))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**","/actuator/health").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(config -> config.authenticationEntryPoint(unauthorized))
                .httpBasic(config -> config.authenticationEntryPoint(unauthorized))
                .build();
    }
}
