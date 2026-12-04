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
