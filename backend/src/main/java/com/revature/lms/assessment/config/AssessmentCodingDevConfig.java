package com.revature.lms.assessment.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.context.annotation.PropertySource;

/**
 * Switches CODING questions ON for the dev profile only, from my own file
 * (resources/assessment/coding-dev.properties) instead of the shared application-dev.yml.
 * test/stage/prod never load it, so there assessment.coding.enabled stays false.
 * An environment variable (ASSESSMENT_CODING_ENABLED=false) can still switch it off in dev.
 */
@Configuration
@Profile("dev")
@PropertySource("classpath:assessment/coding-dev.properties")
public class AssessmentCodingDevConfig {
}
