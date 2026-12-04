package com.revature.lms.assessment.domain.entity;

import com.revature.lms.assessment.AssessmentFixtures;
import com.revature.lms.assessment.domain.enums.AssessmentStatus;
import com.revature.lms.assessment.domain.enums.AttemptStatus;
import com.revature.lms.assessment.domain.enums.QuestionType;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Plain unit tests (no database) for the small helper methods and defaults on the entities. */
class AssessmentEntityTest {

    @Test
    void newAssessmentStartsAsActiveDraftWithNoQuestions() {
        Assessment assessment = Assessment.builder().courseId(1L).title("Quiz").passingScore(50L).maxAttempts(1L).build();

        assertThat(assessment.getStatus()).isEqualTo(AssessmentStatus.DRAFT);
        assertThat(assessment.isActive()).isTrue();
        assertThat(assessment.getQuestions()).isEmpty();
        assertThat(assessment.getPublishedAt()).isNull();
    }

    @Test
    void addQuestionLinksQuestionToAssessmentAndNumbersPositionsFromOne() {
        Assessment quiz = AssessmentFixtures.javaQuiz(1L, 2L);

        assertThat(quiz.getQuestions()).extracting(Question::getPosition).containsExactly(1L, 2L);
        assertThat(quiz.getQuestions()).allSatisfy(q -> assertThat(q.getAssessment()).isSameAs(quiz));
    }

    @Test
    void addOptionLinksOptionToQuestionAndNumbersPositionsFromOne() {
        Question first = AssessmentFixtures.javaQuiz(1L, 2L).getQuestions().get(0);

        assertThat(first.getOptions()).extracting(QuestionOption::getPosition).containsExactly(1L, 2L, 3L);
        assertThat(first.getOptions()).allSatisfy(o -> assertThat(o.getQuestion()).isSameAs(first));
    }

    @Test
    void totalPointsAddsUpEveryQuestion() {
        assertThat(AssessmentFixtures.javaQuiz(1L, 2L).getTotalPoints()).isEqualTo(3L);
    }

    @Test
    void questionTypeDefaultsToSingleChoice() {
        assertThat(Question.builder().prompt("p").points(1L).build().getQuestionType())
                .isEqualTo(QuestionType.SINGLE_CHOICE);
    }

    // ---- step 2b: lifecycle and timing

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-03T10:00:00Z");

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"DRAFT,false", "PUBLISHED,true", "CLOSED,true", "ARCHIVED,false"})
    void learnersSeePublishedAndClosedQuizzesOnly(AssessmentStatus status, boolean visible) {
        Assessment quiz = AssessmentFixtures.javaQuiz(1L, 2L);
        quiz.setStatus(status);

        assertThat(quiz.isVisibleToLearners()).isEqualTo(visible);
    }

    @Test
    void publishedQuizWithoutDueDateAcceptsAttempts() {
        Assessment quiz = AssessmentFixtures.javaQuiz(1L, 2L);
        quiz.setStatus(AssessmentStatus.PUBLISHED);

        assertThat(quiz.acceptsNewAttempts(NOW)).isTrue();
    }

    @Test
    void publishedQuizAcceptsAttemptsOnlyBeforeItsDueDate() {
        Assessment quiz = AssessmentFixtures.javaQuiz(1L, 2L);
        quiz.setStatus(AssessmentStatus.PUBLISHED);
        quiz.setDueAt(NOW);

        assertThat(quiz.acceptsNewAttempts(NOW.minusSeconds(1))).isTrue();
        assertThat(quiz.acceptsNewAttempts(NOW)).isFalse();          // due date reached = acts like CLOSED
        assertThat(quiz.acceptsNewAttempts(NOW.plusDays(1))).isFalse();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = AssessmentStatus.class, names = {"DRAFT", "CLOSED", "ARCHIVED"})
    void onlyPublishedQuizzesAcceptAttempts(AssessmentStatus status) {
        Assessment quiz = AssessmentFixtures.javaQuiz(1L, 2L);
        quiz.setStatus(status);

        assertThat(quiz.acceptsNewAttempts(NOW)).isFalse();
    }

    @Test
    void clearQuestionsRemovesEveryQuestionSoNewOnesStartAtPositionOne() {
        Assessment quiz = AssessmentFixtures.javaQuiz(1L, 2L);

        quiz.clearQuestions();
        quiz.addQuestion(Question.builder().prompt("New").points(1L).build());

        assertThat(quiz.getQuestions()).extracting(Question::getPosition).containsExactly(1L);
    }

    @Test
    void inProgressAttemptHasNoScoreYet() {
        Attempt attempt = AssessmentFixtures.inProgressAttempt(AssessmentFixtures.javaQuiz(1L, 2L), 9L, 1,
                NOW, NOW.plusMinutes(15));

        assertThat(attempt.getStatus()).isEqualTo(AttemptStatus.IN_PROGRESS);
        assertThat(attempt.getDeadlineAt()).isEqualTo(NOW.plusMinutes(15));
        assertThat(attempt.getScore()).isNull();
        assertThat(attempt.getPassed()).isNull();
    }

    @Test
    void newAttemptIsSubmittedAndAddAnswerLinksAnswerToAttempt() {
        Attempt attempt = AssessmentFixtures.attempt(AssessmentFixtures.javaQuiz(1L, 2L), 9L, 1, OffsetDateTime.now());
        AttemptAnswer answer = AttemptAnswer.builder().questionId(10L).selectedOptionId(20L).correct(true).pointsAwarded(2L).build();

        attempt.addAnswer(answer);

        assertThat(attempt.getStatus()).isEqualTo(AttemptStatus.SUBMITTED);
        assertThat(attempt.getAnswers()).containsExactly(answer);
        assertThat(answer.getAttempt()).isSameAs(attempt);
    }
}
