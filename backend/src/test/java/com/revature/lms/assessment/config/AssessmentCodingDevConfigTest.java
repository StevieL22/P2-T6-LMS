package com.revature.lms.assessment.config;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Profile;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * assessment.coding.enabled=true is set ONLY for the dev profile, from my own properties file
 * (no shared application-*.yml is touched). Every other profile keeps the default: false.
 */
class AssessmentCodingDevConfigTest {

    @Test
    void theDevOnlyConfigLoadsMyCodingPropertiesFile() {
        assertThat(AssessmentCodingDevConfig.class.getAnnotation(Profile.class).value()).containsExactly("dev");
        assertThat(AssessmentCodingDevConfig.class.getAnnotation(PropertySource.class).value())
                .containsExactly("classpath:assessment/coding-dev.properties");
    }

    @Test
    void thatFileSwitchesCodingOn() throws IOException {
        Properties properties = new Properties();
        try (InputStream in = new ClassPathResource("assessment/coding-dev.properties").getInputStream()) {
            properties.load(in);
        }
        assertThat(properties.getProperty("assessment.coding.enabled")).isEqualTo("true");
    }
}
