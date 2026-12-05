package com.revature.lms.review.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Review module beans. The clock has its own name ("reviewClock") so it can never clash with another
 * module's Clock bean; services ask for it with @Qualifier(ReviewConfig.CLOCK). Tests pass a fixed clock.
 */
@Configuration
public class ReviewConfig {

    public static final String CLOCK = "reviewClock";

    @Bean(name = CLOCK)
    public Clock reviewClock() {
        return Clock.systemUTC();
    }
}
