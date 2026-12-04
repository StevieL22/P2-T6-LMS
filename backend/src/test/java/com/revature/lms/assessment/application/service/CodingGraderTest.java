package com.revature.lms.assessment.application.service;

import com.revature.lms.assessment.AssessmentFixtures;
import com.revature.lms.assessment.application.dto.RunSamplesResponse;
import com.revature.lms.assessment.application.service.CodingGrader.GradedCode;
import com.revature.lms.assessment.coding.CaseOutput;
import com.revature.lms.assessment.coding.CodeRunResult;
import com.revature.lms.assessment.coding.CodeRunner;
import com.revature.lms.assessment.coding.RunOutcome;
import com.revature.lms.assessment.domain.entity.Question;
import com.revature.lms.assessment.exception.CodingDisabledException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Grading a CODING answer with a FAKE runner (the real one is tested in ProcessJavaCodeRunnerTest).
 * The sample question (AssessmentFixtures.codingQuestion): "greet the name", 9 points, 3 test cases:
 *   1. "Ada"   -> "Hello, Ada"    (sample - learners see it)
 *   2. "Linus" -> "Hello, Linus"  (hidden)
 *   3. "Grace" -> "Hello, Grace"  (hidden)
 */
class CodingGraderTest {

    private final List<List<String>> inputsRun = new ArrayList<>();

    /** A runner that "outputs" the given lines, one per test case, and remembers what it was asked to run. */
    private CodeRunner runnerAnswering(CaseOutput... outputs) {
        return (language, code, inputs) -> {
            inputsRun.add(inputs);
            return new CodeRunResult(true, null, List.of(outputs).subList(0, inputs.size()));
        };
    }

    private static CaseOutput ok(String stdout) {
        return new CaseOutput(RunOutcome.OK, stdout);
    }

    private final Question question = AssessmentFixtures.codingQuestion(9L);

    @Test
    void allTestsPassGivesFullPoints() {
        CodingGrader grader = new CodingGrader(
                runnerAnswering(ok("Hello, Ada\n"), ok("Hello, Linus"), ok("Hello, Grace\r\n")), new CodingSettings(true));

        GradedCode graded = grader.grade(question, "code");

        assertThat(graded.testsPassed()).isEqualTo(3);
        assertThat(graded.testsTotal()).isEqualTo(3);
        assertThat(graded.pointsAwarded()).isEqualTo(9);
        assertThat(graded.allPassed()).isTrue();
        assertThat(inputsRun).containsExactly(List.of("Ada", "Linus", "Grace"));   // ALL cases, hidden too
    }

    @Test
    void pointsArePointsTimesPassedOverTotalRoundedDown() {
        CodingGrader grader = new CodingGrader(
                runnerAnswering(ok("Hello, Ada"), ok("Hello, Linus"), ok("Hi, Grace")), new CodingSettings(true));
        Question tenPoints = AssessmentFixtures.codingQuestion(10L);

        GradedCode graded = grader.grade(tenPoints, "code");

        assertThat(graded.testsPassed()).isEqualTo(2);
        assertThat(graded.pointsAwarded()).isEqualTo(6);    // 10 * 2 / 3 = 6.67 -> 6
        assertThat(graded.allPassed()).isFalse();
    }

    @Test
    void timeoutsAndCrashesCountAsFailedTests() {
        CodingGrader grader = new CodingGrader(runnerAnswering(
                ok("Hello, Ada"), new CaseOutput(RunOutcome.TIMEOUT, ""), new CaseOutput(RunOutcome.RUNTIME_ERROR, "Hello, Grace")),
                new CodingSettings(true));

        assertThat(grader.grade(question, "code").testsPassed()).isEqualTo(1);
    }

    @Test
    void codeThatDoesNotCompileScoresZero() {
        CodeRunner broken = (language, code, inputs) -> new CodeRunResult(false, "Main.java:3: error", List.of());
        CodingGrader grader = new CodingGrader(broken, new CodingSettings(true));

        GradedCode graded = grader.grade(question, "code");

        assertThat(graded.testsPassed()).isZero();
        assertThat(graded.testsTotal()).isEqualTo(3);
        assertThat(graded.pointsAwarded()).isZero();
    }

    @Test
    void runSamplesRunsOnlyTheSampleCasesAndShowsTheirDetails() {
        CodingGrader grader = new CodingGrader(runnerAnswering(ok("Hello, Ada\n")), new CodingSettings(true));

        RunSamplesResponse response = grader.runSamples(question, "code");

        assertThat(inputsRun).containsExactly(List.of("Ada"));     // hidden inputs never even run here
        assertThat(response.compiled()).isTrue();
        assertThat(response.results()).hasSize(1);
        RunSamplesResponse.SampleResult sample = response.results().getFirst();
        assertThat(sample.number()).isEqualTo(1);
        assertThat(sample.input()).isEqualTo("Ada");
        assertThat(sample.expectedOutput()).isEqualTo("Hello, Ada");
        assertThat(sample.actualOutput()).isEqualTo("Hello, Ada\n");
        assertThat(sample.passed()).isTrue();
        assertThat(sample.outcome()).isEqualTo(RunOutcome.OK);
        assertThat(response.toString()).doesNotContain("Linus", "Grace");
    }

    @Test
    void runSamplesShowsTheCompileError() {
        CodeRunner broken = (language, code, inputs) -> new CodeRunResult(false, "Main.java:3: error: ';' expected", List.of());

        RunSamplesResponse response = new CodingGrader(broken, new CodingSettings(true)).runSamples(question, "code");

        assertThat(response.compiled()).isFalse();
        assertThat(response.compileError()).contains("';' expected");
        assertThat(response.results()).isEmpty();
    }

    @Test
    void nothingRunsWhenCodingIsDisabled() {
        CodingGrader grader = new CodingGrader(runnerAnswering(ok("x")), new CodingSettings(false));

        assertThatThrownBy(() -> grader.grade(question, "code")).isInstanceOf(CodingDisabledException.class);
        assertThatThrownBy(() -> grader.runSamples(question, "code")).isInstanceOf(CodingDisabledException.class);
        assertThat(inputsRun).isEmpty();
    }

    @Test
    void codingIsOffUnlessSwitchedOn() {
        assertThat(new CodingSettings(false).isEnabled()).isFalse();
        assertThat(CodingSettings.ENABLED_PROPERTY).isEqualTo("assessment.coding.enabled");
    }
}
