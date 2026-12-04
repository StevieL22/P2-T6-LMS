package com.revature.lms.assessment.repository;

import com.revature.lms.assessment.AssessmentFixtures;
import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.entity.Question;
import com.revature.lms.assessment.domain.entity.QuestionOption;
import com.revature.lms.assessment.domain.enums.AssessmentStatus;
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
    void findByCourseAndStatusReturnsOnlyPublishedOnesForLearners() {
        Assessment published = AssessmentFixtures.javaQuiz(COURSE_ID, TRAINER_ID);
        published.setStatus(AssessmentStatus.PUBLISHED);
        published = assessmentRepository.save(published);
        assessmentRepository.save(AssessmentFixtures.javaQuiz(COURSE_ID, TRAINER_ID)); // still DRAFT

        List<Assessment> result = assessmentRepository
                .findByCourseIdAndStatusAndActiveTrueOrderByIdAsc(COURSE_ID, AssessmentStatus.PUBLISHED);

        assertThat(result).extracting(Assessment::getId).containsExactly(published.getId());
    }
}
