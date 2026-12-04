package com.revature.lms.assessment.config;

import com.revature.lms.assessment.coding.CodeRunner;
import com.revature.lms.assessment.coding.CodeRunnerLimits;
import com.revature.lms.assessment.coding.ProcessJavaCodeRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;

/**
 * The code runner bean. Named "assessmentCodeRunner" so it can't clash with another module's bean.
 * It always exists, but CodingGrader refuses to use it unless assessment.coding.enabled=true.
 * Runs happen in folders under the system temp directory, deleted after each run.
 */
@Configuration
public class AssessmentCodingConfig {

    @Bean(name = "assessmentCodeRunner")
    public CodeRunner assessmentCodeRunner() {
        return new ProcessJavaCodeRunner(CodeRunnerLimits.DEFAULTS,
                Path.of(System.getProperty("java.io.tmpdir"), "lms-assessment-code-runs"));
    }
}
