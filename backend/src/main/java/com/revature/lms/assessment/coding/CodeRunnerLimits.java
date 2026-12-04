package com.revature.lms.assessment.coding;

import java.time.Duration;

/**
 * Limits for every run, so one learner's program can't take the server down.
 *
 * @param compileTimeout    max time for javac
 * @param runTimeout        max time for ONE run (one test case)
 * @param maxOutputBytes    stdout beyond this is cut off and the run is killed
 * @param maxHeapMb         -Xmx of the learner's JVM
 * @param maxConcurrentRuns how many compile/run jobs may happen at the same time on this server
 */
public record CodeRunnerLimits(Duration compileTimeout, Duration runTimeout, int maxOutputBytes, int maxHeapMb,
                               int maxConcurrentRuns) {

    /** ~5 s per test case, 64 KB of output, 128 MB of heap, 2 jobs at a time. */
    public static final CodeRunnerLimits DEFAULTS =
            new CodeRunnerLimits(Duration.ofSeconds(20), Duration.ofSeconds(5), 64 * 1024, 128, 2);
}
