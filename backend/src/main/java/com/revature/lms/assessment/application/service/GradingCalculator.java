package com.revature.lms.assessment.application.service;

/**
 * The grading maths, kept in one tiny class so it is easy to test and to explain.
 *
 * score  = earned * 100 / total, rounded DOWN to a whole percent (the score column holds whole numbers).
 * passed = score >= passingScore.
 *
 * Why round down? It keeps the score the learner SEES consistent with pass/fail. 2 of 3 points is
 * 66.67%: shown as 66, it fails a pass mark of 67. Rounded to 67 it would read "67%, pass mark 67, FAILED".
 * For a whole-number pass mark p, "rounded-down score >= p" is exactly the same as "real percentage >= p".
 */
public final class GradingCalculator {

    private GradingCalculator() {
    }

    public static Grade grade(long earnedPoints, long totalPoints, long passingScore) {
        if (totalPoints <= 0) {
            throw new IllegalArgumentException("A quiz must be worth more than 0 points to be graded.");
        }
        if (earnedPoints < 0 || earnedPoints > totalPoints) {
            throw new IllegalArgumentException("Earned points must be between 0 and " + totalPoints + ".");
        }
        long score = earnedPoints * 100 / totalPoints;   // integer division = rounds down
        return new Grade(score, score >= passingScore);
    }

    /** A whole-number percentage (0-100) and whether it reaches the pass mark. */
    public record Grade(long score, boolean passed) {
    }
}
