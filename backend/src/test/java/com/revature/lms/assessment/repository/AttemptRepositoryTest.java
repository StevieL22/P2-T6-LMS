package com.revature.lms.assessment.repository;

import com.revature.lms.assessment.AssessmentFixtures;
import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.entity.Attempt;
import com.revature.lms.assessment.domain.entity.AttemptAnswer;
import com.revature.lms.assessment.domain.entity.Question;
import com.revature.lms.assessment.domain.enums.AttemptStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
class AttemptRepositoryTest {

    private static final Long LEARNER_ID = 7L;
    private static final Long OTHER_LEARNER_ID = 8L;
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-03T10:00:00Z");

    @Autowired
    private AttemptRepository attemptRepository;

    @Autowired
    private AssessmentRepository assessmentRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Assessment quiz;

    @BeforeEach
    void saveQuiz() {
        quiz = assessmentRepository.saveAndFlush(AssessmentFixtures.javaQuiz(100L, 5L));
    }

    @Test
    void savingAnAttemptAlsoSavesItsAnswersAndDefaultsToSubmitted() {
        Question q1 = quiz.getQuestions().get(0);
        Attempt attempt = AssessmentFixtures.attempt(quiz, LEARNER_ID, 1, NOW);
        attempt.addAnswer(AttemptAnswer.builder()
                .questionId(q1.getId())
                .selectedOptionId(q1.getOptions().get(0).getId())
                .correct(true)
                .pointsAwarded(2L)
                .build());
        Long id = attemptRepository.save(attempt).getId();
        entityManager.flush();
        entityManager.clear();

        Attempt loaded = attemptRepository.findById(id).orElseThrow();

        assertThat(loaded.getAssessment().getId()).isEqualTo(quiz.getId());
        assertThat(loaded.getStatus().name()).isEqualTo("SUBMITTED");
        assertThat(loaded.getAnswers()).singleElement().satisfies(answer -> {
            assertThat(answer.getQuestionId()).isEqualTo(q1.getId());
            assertThat(answer.isCorrect()).isTrue();
            assertThat(answer.getPointsAwarded()).isEqualTo(2L);
        });
    }

    @Test
    void countByAssessmentAndUserCountsOnlyThatLearnersAttempts() {
        attemptRepository.save(AssessmentFixtures.attempt(quiz, LEARNER_ID, 1, NOW));
        attemptRepository.save(AssessmentFixtures.attempt(quiz, LEARNER_ID, 2, NOW.plusMinutes(5)));
        attemptRepository.save(AssessmentFixtures.attempt(quiz, OTHER_LEARNER_ID, 1, NOW));

        assertThat(attemptRepository.countByAssessmentIdAndUserId(quiz.getId(), LEARNER_ID)).isEqualTo(2);
        assertThat(attemptRepository.countByAssessmentIdAndUserId(quiz.getId(), 999L)).isZero();
    }

    @Test
    void learnerHistoryIsOrderedByAttemptNumber() {
        attemptRepository.save(AssessmentFixtures.attempt(quiz, LEARNER_ID, 2, NOW.plusMinutes(5)));
        attemptRepository.save(AssessmentFixtures.attempt(quiz, LEARNER_ID, 1, NOW));
        attemptRepository.save(AssessmentFixtures.attempt(quiz, OTHER_LEARNER_ID, 1, NOW));

        assertThat(attemptRepository.findByAssessmentIdAndUserIdOrderByAttemptNumberAsc(quiz.getId(), LEARNER_ID))
                .extracting(Attempt::getAttemptNumber)
                .containsExactly(1L, 2L);
    }

    @Test
    void trainerViewPagesAllAttemptsNewestFirst() {
        Attempt older = attemptRepository.save(AssessmentFixtures.attempt(quiz, LEARNER_ID, 1, NOW));
        Attempt newer = attemptRepository.save(AssessmentFixtures.attempt(quiz, OTHER_LEARNER_ID, 1, NOW.plusHours(1)));

        Page<Attempt> page = attemptRepository.findByAssessmentIdOrderBySubmittedAtDesc(quiz.getId(), PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).extracting(Attempt::getId).containsExactly(newer.getId(), older.getId());
    }

    @Test
    void inProgressAttemptIsSavedWithStartTimeAndDeadlineButNoScore() {
        Attempt started = AssessmentFixtures.inProgressAttempt(quiz, LEARNER_ID, 1, NOW, NOW.plusMinutes(15));
        Long id = attemptRepository.saveAndFlush(started).getId();
        entityManager.clear();

        Attempt loaded = attemptRepository.findById(id).orElseThrow();

        assertThat(loaded.getStatus().name()).isEqualTo("IN_PROGRESS");
        assertThat(loaded.getStartedAt().toInstant()).isEqualTo(NOW.toInstant());
        assertThat(loaded.getDeadlineAt().toInstant()).isEqualTo(NOW.plusMinutes(15).toInstant());
        assertThat(loaded.getEarnedPoints()).isNull();
        assertThat(loaded.getPassed()).isNull();
        assertThat(loaded.getSubmittedAt()).isNull();
    }

    @Test
    void findsTheLearnersOpenAttemptByStatus() {
        attemptRepository.save(AssessmentFixtures.attempt(quiz, LEARNER_ID, 1, NOW));                        // SUBMITTED
        Attempt open = attemptRepository.save(
                AssessmentFixtures.inProgressAttempt(quiz, LEARNER_ID, 2, NOW, null));                          // IN_PROGRESS
        attemptRepository.save(AssessmentFixtures.inProgressAttempt(quiz, OTHER_LEARNER_ID, 1, NOW, null));    // someone else's

        assertThat(attemptRepository.findByAssessmentIdAndUserIdAndStatus(quiz.getId(), LEARNER_ID, AttemptStatus.IN_PROGRESS))
                .get().extracting(Attempt::getId).isEqualTo(open.getId());
        assertThat(attemptRepository.findByAssessmentIdAndUserIdAndStatus(quiz.getId(), 999L, AttemptStatus.IN_PROGRESS))
                .isEmpty();
    }

    @Test
    void databaseRejectsTheSameAttemptNumberTwiceForOneLearner() {
        attemptRepository.saveAndFlush(AssessmentFixtures.attempt(quiz, LEARNER_ID, 1, NOW));

        // Simulates a double-click on "Submit": both requests think they are attempt #1.
        assertThatThrownBy(() -> attemptRepository.saveAndFlush(AssessmentFixtures.attempt(quiz, LEARNER_ID, 1, NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
