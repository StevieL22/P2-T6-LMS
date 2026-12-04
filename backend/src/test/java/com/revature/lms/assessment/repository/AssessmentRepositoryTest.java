package com.revature.lms.assessment.repository;

import com.revature.lms.assessment.AssessmentFixtures;
import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.entity.Question;
import com.revature.lms.assessment.domain.entity.QuestionOption;
import com.revature.lms.assessment.domain.entity.QuestionTestCase;
import com.revature.lms.assessment.domain.enums.AssessmentStatus;
import com.revature.lms.assessment.domain.enums.CodeLanguage;
import com.revature.lms.assessment.domain.enums.QuestionType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Repository tests on the in-memory H2 database (test profile: tables are built from the entities).
 * Each test runs in a transaction that is rolled back afterwards, so tests don't affect each other.
 */
@DataJpaTest
@ActiveProfiles("test")
class AssessmentRepositoryTest {

    private static final Long COURSE_ID = 100L;
    private static final Long OTHER_COURSE_ID = 200L;
    private static final Long TRAINER_ID = 5L;

    @Autowired
    private AssessmentRepository assessmentRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void savingAnAssessmentAlsoSavesItsQuestionsAndOptionsInOrder() {
        Long id = assessmentRepository.save(AssessmentFixtures.javaQuiz(COURSE_ID, TRAINER_ID)).getId();
        entityManager.flush();
        entityManager.clear(); // forget the cached objects so the next read really comes from the database

        Assessment loaded = assessmentRepository.findById(id).orElseThrow();

        assertThat(loaded.getQuestions()).extracting(Question::getPrompt)
                .containsExactly("Which type holds whole numbers?", "Java is statically typed.");
        assertThat(loaded.getQuestions().get(0).getOptions()).extracting(QuestionOption::getOptionText)
                .containsExactly("int", "String", "boolean");
        assertThat(loaded.getQuestions().get(0).getOptions()).extracting(QuestionOption::isCorrect)
                .containsExactly(true, false, false);
    }

    @Test
    void aCodingQuestionIsSavedWithItsTestCasesInOrder() {
        Assessment quiz = AssessmentFixtures.javaQuiz(COURSE_ID, TRAINER_ID);
        quiz.addQuestion(AssessmentFixtures.codingQuestion(9L));
        Long id = assessmentRepository.save(quiz).getId();
        entityManager.flush();
        entityManager.clear();

        Question coding = assessmentRepository.findById(id).orElseThrow().getQuestions().get(2);

        assertThat(coding.getQuestionType()).isEqualTo(QuestionType.CODING);
        assertThat(coding.getLanguage()).isEqualTo(CodeLanguage.JAVA);
        assertThat(coding.getStarterCode()).contains("public class Main");
        assertThat(coding.getTestCases()).extracting(QuestionTestCase::getInput).containsExactly("Ada", "Linus", "Grace");
        assertThat(coding.getTestCases()).extracting(QuestionTestCase::isSample).containsExactly(true, false, false);
        assertThat(assessmentRepository.findById(id).orElseThrow().getTotalPoints()).isEqualTo(12L);
    }

    @Test
    void newAssessmentIsSavedAsActiveDraftWithTimestampsAndAuditUser() {
        Assessment saved = assessmentRepository.saveAndFlush(AssessmentFixtures.javaQuiz(COURSE_ID, TRAINER_ID));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getStatus()).isEqualTo(AssessmentStatus.DRAFT);
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getCreatedBy()).isEqualTo(TRAINER_ID);
    }

    @Test
    void updatingAnAssessmentRefreshesUpdatedAtButKeepsCreatedAt() throws InterruptedException {
        Assessment saved = assessmentRepository.saveAndFlush(AssessmentFixtures.javaQuiz(COURSE_ID, TRAINER_ID));
        var createdAt = saved.getCreatedAt();
        var firstUpdatedAt = saved.getUpdatedAt();
        Thread.sleep(5); // make sure the clock moves on

        saved.setTitle("Java Basics Quiz v2");
        assessmentRepository.saveAndFlush(saved);

        assertThat(saved.getCreatedAt()).isEqualTo(createdAt);
        assertThat(saved.getUpdatedAt()).isAfter(firstUpdatedAt);
    }

    @Test
    void findByIdAndActiveTrueHidesSoftDeletedAssessments() {
        Assessment kept = assessmentRepository.save(AssessmentFixtures.javaQuiz(COURSE_ID, TRAINER_ID));
        Assessment deleted = AssessmentFixtures.javaQuiz(COURSE_ID, TRAINER_ID);
        deleted.setActive(false);
        deleted = assessmentRepository.save(deleted);

        assertThat(assessmentRepository.findByIdAndActiveTrue(kept.getId())).isPresent();
        assertThat(assessmentRepository.findByIdAndActiveTrue(deleted.getId())).isEmpty();
    }

    @Test
    void findByCourseReturnsOnlyThatCoursesActiveAssessments() {
        Assessment first = assessmentRepository.save(AssessmentFixtures.javaQuiz(COURSE_ID, TRAINER_ID));
        Assessment second = assessmentRepository.save(AssessmentFixtures.javaQuiz(COURSE_ID, TRAINER_ID));
        assessmentRepository.save(AssessmentFixtures.javaQuiz(OTHER_COURSE_ID, TRAINER_ID));
        Assessment deleted = AssessmentFixtures.javaQuiz(COURSE_ID, TRAINER_ID);
        deleted.setActive(false);
        assessmentRepository.save(deleted);

        List<Assessment> result = assessmentRepository.findByCourseIdAndActiveTrueOrderByIdAsc(COURSE_ID);

        assertThat(result).extracting(Assessment::getId).containsExactly(first.getId(), second.getId());
    }

    @Test
    void findByCourseAndStatusInReturnsOnlyTheRequestedStatusesForLearners() {
        Assessment published = saveWithStatus(AssessmentStatus.PUBLISHED);
        Assessment closed = saveWithStatus(AssessmentStatus.CLOSED);
        saveWithStatus(AssessmentStatus.DRAFT);
        saveWithStatus(AssessmentStatus.ARCHIVED);

        List<Assessment> result = assessmentRepository.findByCourseIdAndStatusInAndActiveTrueOrderByIdAsc(
                COURSE_ID, java.util.Set.of(AssessmentStatus.PUBLISHED, AssessmentStatus.CLOSED));

        assertThat(result).extracting(Assessment::getId).containsExactly(published.getId(), closed.getId());
    }

    @Test
    void timeLimitAndDueDateAreSavedAndReadBack() {
        var dueAt = java.time.OffsetDateTime.parse("2026-12-31T23:59:00Z");
        Assessment quiz = AssessmentFixtures.javaQuiz(COURSE_ID, TRAINER_ID);
        quiz.setTimeLimitMinutes(15L);
        quiz.setDueAt(dueAt);
        Long id = assessmentRepository.saveAndFlush(quiz).getId();
        entityManager.clear();

        Assessment loaded = assessmentRepository.findById(id).orElseThrow();

        assertThat(loaded.getTimeLimitMinutes()).isEqualTo(15L);
        assertThat(loaded.getDueAt().toInstant()).isEqualTo(dueAt.toInstant());
    }

    /**
     * Editing a DRAFT replaces all its questions. The old rows must be DELETED before the new rows
     * are INSERTED, otherwise the new question 1 clashes with the old question 1 on the
     * UNIQUE (assessment_id, position) constraint. Hibernate normally runs inserts before deletes,
     * so the service clears the list and calls flush() in between - this test proves that works.
     */
    @Test
    void replacingAllQuestionsOfADraftWorksWhenOldOnesAreFlushedFirst() {
        Assessment quiz = assessmentRepository.saveAndFlush(AssessmentFixtures.javaQuiz(COURSE_ID, TRAINER_ID));

        quiz.clearQuestions();
        assessmentRepository.flush();
        Question replacement = Question.builder().prompt("Brand new question").points(5L).build();
        replacement.addOption(QuestionOption.builder().optionText("Yes").correct(true).build());
        replacement.addOption(QuestionOption.builder().optionText("No").correct(false).build());
        quiz.addQuestion(replacement);
        assessmentRepository.flush();
        entityManager.clear();

        Assessment loaded = assessmentRepository.findById(quiz.getId()).orElseThrow();
        assertThat(loaded.getQuestions()).extracting(Question::getPrompt).containsExactly("Brand new question");
        assertThat(loaded.getQuestions().get(0).getPosition()).isEqualTo(1L);
        assertThat(loaded.getTotalPoints()).isEqualTo(5L);
    }

    private Assessment saveWithStatus(AssessmentStatus status) {
        Assessment quiz = AssessmentFixtures.javaQuiz(COURSE_ID, TRAINER_ID);
        quiz.setStatus(status);
        return assessmentRepository.save(quiz);
    }
}
