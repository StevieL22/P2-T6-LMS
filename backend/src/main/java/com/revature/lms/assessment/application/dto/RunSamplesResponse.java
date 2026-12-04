package com.revature.lms.assessment.application.dto;

import com.revature.lms.assessment.coding.RunOutcome;

import java.util.List;

/**
 * Result of "Run samples": the SAMPLE test cases only (learners can already see those), with what the
 * program printed. Hidden test cases are never run or mentioned here.
 */
public record RunSamplesResponse(boolean compiled, String compileError, List<SampleResult> results) {

    /** number = 1, 2, ... in the order the samples are shown. */
    public record SampleResult(int number, String input, String expectedOutput, String actualOutput, boolean passed,
                               RunOutcome outcome) {
    }
}
