package com.revature.lms.assessment;

import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.entity.Attempt;
import com.revature.lms.assessment.domain.entity.Question;
import com.revature.lms.assessment.domain.entity.QuestionOption;
import com.revature.lms.assessment.domain.entity.QuestionTestCase;
import com.revature.lms.assessment.domain.enums.AttemptStatus;
import com.revature.lms.assessment.domain.enums.CodeLanguage;
import com.revature.lms.assessment.domain.enums.QuestionType;

import java.time.OffsetDateTime;

/**
 * Sample data shared by the assessment tests, so every test talks about the same small quiz:
 * Q1 (2 points, single choice, correct = "int") and Q2 (1 point, true/false, correct = "True").
 */
public final class AssessmentFixtures {

    private AssessmentFixtures() {
    }

    public static Assessment javaQuiz(Long courseId, Long trainerId) {
        Assessment quiz = Assessment.builder()
                .courseId(courseId)
                .title("Java Basics Quiz")
                .description("Variables and types")
                .passingScore(70L)
                .maxAttempts(3L)
                .createdBy(trainerId)
                .updatedBy(trainerId)
                .build();

        Question q1 = Question.builder()
                .prompt("Which type holds whole numbers?")
                .questionType(QuestionType.SINGLE_CHOICE)
                .points(2L)
                .build();
        q1.addOption(QuestionOption.builder().optionText("int").correct(true).build());
        q1.addOption(QuestionOption.builder().optionText("String").correct(false).build());
        q1.addOption(QuestionOption.builder().optionText("boolean").correct(false).build());

        Question q2 = Question.builder()
                .prompt("Java is statically typed.")
                .questionType(QuestionType.TRUE_FALSE)
                .points(1L)
                .build();
        q2.addOption(QuestionOption.builder().optionText("True").correct(true).build());
        q2.addOption(QuestionOption.builder().optionText("False").correct(false).build());

        quiz.addQuestion(q1);
        quiz.addQuestion(q2);
        return quiz;
    }

    /** Starter code for the CODING question: reads a name, should print "Hello, <name>". */
    public static final String GREETING_STARTER = """
            import java.util.Scanner;

            public class Main {
                public static void main(String[] args) {
                    Scanner in = new Scanner(System.in);
                    String name = in.nextLine();
                    // print "Hello, " + name
                }
            }
            """;

    /**
     * A CODING question (Java): 1 sample test case learners see, 2 hidden ones they never see.
     *   "Ada" -> "Hello, Ada" (sample), "Linus" -> "Hello, Linus" (hidden), "Grace" -> "Hello, Grace" (hidden)
     */
    public static Question codingQuestion(long points) {
        Question question = Question.builder()
                .prompt("Read a name and greet it.")
                .questionType(QuestionType.CODING)
                .points(points)
                .language(CodeLanguage.JAVA)
                .starterCode(GREETING_STARTER)
                .build();
        question.addTestCase(QuestionTestCase.builder().input("Ada").expectedOutput("Hello, Ada").sample(true).build());
        question.addTestCase(QuestionTestCase.builder().input("Linus").expectedOutput("Hello, Linus").sample(false).build());
        question.addTestCase(QuestionTestCase.builder().input("Grace").expectedOutput("Hello, Grace").sample(false).build());
        return question;
    }

    /** A graded attempt (started 10 minutes before it was submitted) with no answers. */
    public static Attempt attempt(Assessment assessment, Long userId, long attemptNumber, OffsetDateTime submittedAt) {
        return Attempt.builder()
                .assessment(assessment)
                .userId(userId)
                .attemptNumber(attemptNumber)
                .startedAt(submittedAt.minusMinutes(10))
                .earnedPoints(2L)
                .totalPoints(3L)
                .score(67L)
                .passed(false)
                .submittedAt(submittedAt)
                .build();
    }

    /** An attempt the learner has started but not submitted yet: no score, no points, no pass/fail. */
    public static Attempt inProgressAttempt(Assessment assessment, Long userId, long attemptNumber,
                                            OffsetDateTime startedAt, OffsetDateTime deadlineAt) {
        return Attempt.builder()
                .assessment(assessment)
                .userId(userId)
                .attemptNumber(attemptNumber)
                .status(AttemptStatus.IN_PROGRESS)
                .startedAt(startedAt)
                .deadlineAt(deadlineAt)
                .build();
    }
}
