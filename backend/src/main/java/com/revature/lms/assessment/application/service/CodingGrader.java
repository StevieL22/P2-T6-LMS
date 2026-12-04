package com.revature.lms.assessment.application.service;

import com.revature.lms.assessment.application.dto.RunSamplesResponse;
import com.revature.lms.assessment.application.dto.RunSamplesResponse.SampleResult;
import com.revature.lms.assessment.coding.CaseOutput;
import com.revature.lms.assessment.coding.CodeRunResult;
import com.revature.lms.assessment.coding.CodeRunner;
import com.revature.lms.assessment.coding.OutputComparator;
import com.revature.lms.assessment.coding.RunOutcome;
import com.revature.lms.assessment.domain.entity.Question;
import com.revature.lms.assessment.domain.entity.QuestionTestCase;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Grades CODING answers. On submit the code is run against ALL test cases (hidden ones too):
 * points = question points * passed / total, rounded down (like the quiz score). Before submitting,
 * a learner may run only the SAMPLE cases. A test passes only if the run ended normally (RunOutcome.OK)
 * and the output matches (see OutputComparator).
 */
@Component
public class CodingGrader {

    private final CodeRunner runner;
    private final CodingSettings settings;

    public CodingGrader(@Qualifier("assessmentCodeRunner") CodeRunner runner, CodingSettings settings) {
        this.runner = runner;
        this.settings = settings;
    }

    /** How a CODING answer did. allPassed = every test passed (shown as "Correct"). */
    public record GradedCode(long testsPassed, long testsTotal, long pointsAwarded, boolean allPassed) {
    }

    public GradedCode grade(Question question, String code) {
        settings.requireEnabled();
        List<QuestionTestCase> tests = question.getTestCases();
        CodeRunResult result = runner.run(question.getLanguage(), code,
                tests.stream().map(QuestionTestCase::getInput).toList());

        long passed = 0;
        if (result.compiled()) {
            for (int i = 0; i < tests.size(); i++) {
                if (passes(tests.get(i), result.outputs().get(i))) {
                    passed++;
                }
            }
        }
        long total = tests.size();
        long points = question.getPoints() * passed / total;
        return new GradedCode(passed, total, points, passed == total);
    }

    public RunSamplesResponse runSamples(Question question, String code) {
        settings.requireEnabled();
        List<QuestionTestCase> samples = question.getTestCases().stream().filter(QuestionTestCase::isSample).toList();
        CodeRunResult result = runner.run(question.getLanguage(), code,
                samples.stream().map(QuestionTestCase::getInput).toList());
        if (!result.compiled()) {
            return new RunSamplesResponse(false, result.compileError(), List.of());
        }

        List<SampleResult> results = new ArrayList<>();
        for (int i = 0; i < samples.size(); i++) {
            QuestionTestCase sample = samples.get(i);
            CaseOutput output = result.outputs().get(i);
            results.add(new SampleResult(i + 1, sample.getInput(), sample.getExpectedOutput(), output.stdout(),
                    passes(sample, output), output.outcome()));
        }
        return new RunSamplesResponse(true, null, results);
    }

    private static boolean passes(QuestionTestCase test, CaseOutput output) {
        return output.outcome() == RunOutcome.OK && OutputComparator.matches(test.getExpectedOutput(), output.stdout());
    }
}
