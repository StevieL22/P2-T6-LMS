package com.revature.lms.assessment.application.service;

import com.revature.lms.assessment.exception.CodingDisabledException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Whether CODING questions may be created and run. OFF unless assessment.coding.enabled=true, which only
 * the dev profile sets (config/AssessmentCodingDevConfig) - code runs without a container sandbox.
 */
@Component
public class CodingSettings {

    public static final String ENABLED_PROPERTY = "assessment.coding.enabled";

    private final boolean enabled;

    public CodingSettings(@Value("${" + ENABLED_PROPERTY + ":false}") boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void requireEnabled() {
        if (!enabled) {
            throw new CodingDisabledException();
        }
    }
}
