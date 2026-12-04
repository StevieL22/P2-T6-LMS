package com.revature.lms.assessment.application.service;

import com.revature.lms.assessment.application.service.GradingCalculator.Grade;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The grading maths, on its own (no Spring, no mocks).
 *
 * score  = earned * 100 / total, rounded DOWN to a whole percent (the score column is a whole number).
 * passed = score >= passingScore.
 * Rounding down is what keeps those two consistent: 2 out of 3 is 66.67%, shown as 66, and it
 * fails a pass mark of 67. If we rounded to 67, a learner could see "67%, pass mark 67, FAILED".
 */
class GradingCalculatorTest {

    @ParameterizedTest(name = "{0}/{1} points with pass mark {2}% -> score {3}, passed {4}")
    @CsvSource({
            // earned, total, passingScore, expectedScore, expectedPassed
            "3,    3,    70, 100, true",   // full marks
            "0,    3,    70,   0, false",  // nothing right
            "2,    3,    66,  66, true",   // 66.67% -> 66, passes 66
            "2,    3,    67,  66, false",  // 66.67% -> 66, fails 67 (never shown as 67)
            "7,   10,    70,  70, true",   // exactly on the pass mark passes
            "699, 1000,  70,  69, false",  // 69.9% is NOT rounded up to 70
            "0,    5,     0,   0, true",   // pass mark 0: everyone passes
            "1,    3,   100,  33, false"
    })
    void scoreIsAWholePercentRoundedDownAndPassedMeansScoreReachesThePassMark(
            long earned, long total, long passingScore, long expectedScore, boolean expectedPassed) {

        Grade grade = GradingCalculator.grade(earned, total, passingScore);

        assertThat(grade.score()).isEqualTo(expectedScore);
        assertThat(grade.passed()).isEqualTo(expectedPassed);
    }

    @Test
    void aQuizWithZeroTotalPointsCannotBeGraded() {
        assertThatThrownBy(() -> GradingCalculator.grade(0, 0, 50))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void earnedPointsMustBeBetweenZeroAndTheTotal() {
        assertThatThrownBy(() -> GradingCalculator.grade(4, 3, 50)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GradingCalculator.grade(-1, 3, 50)).isInstanceOf(IllegalArgumentException.class);
    }
}
