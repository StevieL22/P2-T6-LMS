package com.revature.lms.common;

import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import static org.junit.jupiter.api.Assertions.*;

class SecurityConfigurationTest {

    @Test
    void corsConfigurationAllowsFrontendOriginAndExpectedMethods() {
        security configuration = new security();
        CorsConfigurationSource source = configuration.corsConfigurationSource();
        CorsConfiguration cors = source.getCorsConfiguration(nullSafeRequest());

        assertNotNull(cors);
        assertEquals(java.util.List.of("http://localhost:3000"), cors.getAllowedOrigins());
        assertTrue(cors.getAllowedMethods().containsAll(
                java.util.List.of("GET", "POST", "PUT", "DELETE", "OPTIONS")));
        assertEquals(java.util.List.of("*"), cors.getAllowedHeaders());
        assertTrue(Boolean.TRUE.equals(cors.getAllowCredentials()));
    }

    private jakarta.servlet.http.HttpServletRequest nullSafeRequest() {
        return new org.springframework.mock.web.MockHttpServletRequest("GET", "/api/courses");
    }
}
