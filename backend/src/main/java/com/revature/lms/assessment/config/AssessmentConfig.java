package com.revature.lms.assessment.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Beans for the assessment module.
 *
 * The Clock: code asks this clock for "now" instead of calling OffsetDateTime.now() directly.
 * In production it is the real UTC clock; tests pass a FIXED clock, so time rules
 * (due dates, deadlines) are tested with exact, repeatable times. The bean has its own name and is
 * injected with @Qualifier, so it can't clash if another module adds a Clock bean later.
 */
@Configuration
public class AssessmentConfig {

    public static final String CLOCK = "assessmentClock";

    @Bean(CLOCK)
    public Clock assessmentClock() {
        return Clock.systemUTC();
    }
}
