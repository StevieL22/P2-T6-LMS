package com.revature.lms.assessment.application.service;

import com.revature.lms.assessment.AssessmentFixtures;
import com.revature.lms.assessment.application.dto.AssessmentResponse;
import com.revature.lms.assessment.application.dto.AssessmentSummaryResponse;
import com.revature.lms.assessment.application.dto.CreateAssessmentRequest;
import com.revature.lms.assessment.application.dto.OptionRequest;
import com.revature.lms.assessment.application.dto.QuestionRequest;
import com.revature.lms.assessment.application.dto.UpdateSettingsRequest;
import com.revature.lms.assessment.application.mapper.AssessmentMapper;
import com.revature.lms.assessment.application.service.CourseGateway.CourseSummary;
import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.entity.Question;
import com.revature.lms.assessment.domain.enums.AssessmentStatus;
import com.revature.lms.assessment.domain.enums.QuestionType;
import com.revature.lms.assessment.domain.enums.UserRole;
import com.revature.lms.assessment.exception.AssessmentAccessDeniedException;
import com.revature.lms.assessment.exception.AssessmentNotEditableException;
import com.revature.lms.assessment.exception.AssessmentNotFoundException;
import com.revature.lms.assessment.exception.CourseNotFoundException;
import com.revature.lms.assessment.exception.InvalidQuestionException;
import com.revature.lms.assessment.exception.InvalidSettingsException;
import com.revature.lms.assessment.exception.InvalidStatusTransitionException;
import com.revature.lms.assessment.repository.AssessmentRepository;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for AssessmentService: the quiz rules, tested without a database or web layer.
 * The repository and the two gateways are Mockito mocks, so each test decides exactly what
 * "the database" and "the other modules" answer.
 *
 * The clock is FIXED at 2026-12-03 10:00 UTC, so rules about time (due dates, publishedAt)
 * give the same result on every run, on every machine.
 */
@ExtendWith(MockitoExtension.class)
class AssessmentServiceTest {

    private static final Long COURSE_ID = 100L;
    private static final Long QUIZ_ID = 50L;

    private static final Instant NOW_INSTANT = Instant.parse("2026-12-03T10:00:00Z");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(NOW_INSTANT, ZoneOffset.UTC);
    private static final Clock CLOCK = Clock.fixed(NOW_INSTANT, ZoneOffset.UTC);

    private static final CurrentUser OWNER = new CurrentUser(5L, UserRole.TRAINER);
    private static final CurrentUser OTHER_TRAINER = new CurrentUser(6L, UserRole.TRAINER);
    private static final CurrentUser LEARNER = new CurrentUser(7L, UserRole.LEARNER);
    private static final CurrentUser ADMIN = new CurrentUser(1L, UserRole.ADMIN);

    @Mock
    private AssessmentRepository assessmentRepository;

    @Mock
    private CourseGateway courseGateway;

    @Mock
    private LearnerEnrollmentGateway enrollmentGateway;

    private AssessmentService service;

    @BeforeEach
    void setUp() {
        // The mapper is a real object: testing through it proves what the API will really return
        // (e.g. no correct answers for learners).
        service = new AssessmentService(assessmentRepository, courseGateway, enrollmentGateway,
                new AssessmentMapper(CLOCK), new CodingSettings(true), CLOCK);
        lenient().when(courseGateway.findCourse(COURSE_ID))
                .thenReturn(Optional.of(new CourseSummary(COURSE_ID, OWNER.userId(), "Java Fundamentals")));
    }

    // ---------------------------------------------------------------- create

    @Nested
    class Create {

        @Test
        void courseTrainerCreatesDraftQuizWithQuestionsAndOptions() {
            stubSaveAssigningId();

            AssessmentResponse response = service.create(COURSE_ID, validRequest(), OWNER);

            assertThat(response.id()).isEqualTo(QUIZ_ID);
            assertThat(response.courseId()).isEqualTo(COURSE_ID);
            assertThat(response.status()).isEqualTo(AssessmentStatus.DRAFT);
            assertThat(response.acceptingAttempts()).isFalse();
            assertThat(response.totalPoints()).isEqualTo(3L);
            assertThat(response.questions()).extracting(AssessmentResponse.QuestionView::position).containsExactly(1L, 2L);
            assertThat(response.questions().get(0).options())
                    .extracting(AssessmentResponse.OptionView::text, AssessmentResponse.OptionView::correct)
                    .containsExactly(Tuple.tuple("int", true), Tuple.tuple("String", false), Tuple.tuple("boolean", false));

            ArgumentCaptor<Assessment> saved = ArgumentCaptor.forClass(Assessment.class);
            verify(assessmentRepository).save(saved.capture());
            assertThat(saved.getValue().getCreatedBy()).isEqualTo(OWNER.userId());
            assertThat(saved.getValue().getUpdatedBy()).isEqualTo(OWNER.userId());
            assertThat(saved.getValue().getQuestions().get(1).getQuestionType()).isEqualTo(QuestionType.TRUE_FALSE);
        }

        @Test
        void timeLimitAndDueDateAreStored() {
            stubSaveAssigningId();
            OffsetDateTime dueAt = NOW.plusDays(7);

            AssessmentResponse response = service.create(COURSE_ID, requestWithTiming(15L, dueAt), OWNER);

            assertThat(response.timeLimitMinutes()).isEqualTo(15L);
            assertThat(response.dueAt()).isEqualTo(dueAt);
        }

        @Test
        void quizWithoutTimingHasNoLimitAndNoDueDate() {
            stubSaveAssigningId();

            AssessmentResponse response = service.create(COURSE_ID, validRequest(), OWNER);

            assertThat(response.timeLimitMinutes()).isNull();
            assertThat(response.dueAt()).isNull();
        }

        @Test
        void dueDateInThePastIsRejected() {
            assertInvalidSettings(() -> service.create(COURSE_ID, requestWithTiming(null, NOW.minusMinutes(1)), OWNER));
            verify(assessmentRepository, never()).save(any());
        }

        @Test
        void adminCanCreateAQuizInAnyCourse() {
            when(assessmentRepository.save(any(Assessment.class))).thenAnswer(call -> call.getArgument(0));

            assertThat(service.create(COURSE_ID, validRequest(), ADMIN).status()).isEqualTo(AssessmentStatus.DRAFT);
        }

        @Test
        void trainerOfAnotherCourseIsForbidden() {
            assertForbidden(() -> service.create(COURSE_ID, validRequest(), OTHER_TRAINER), "NOT_COURSE_OWNER");
            verify(assessmentRepository, never()).save(any());
        }

        @Test
        void learnerIsForbidden() {
            assertForbidden(() -> service.create(COURSE_ID, validRequest(), LEARNER), "NOT_COURSE_OWNER");
            verify(assessmentRepository, never()).save(any());
        }

        @Test
        void unknownCourseIsNotFound() {
            when(courseGateway.findCourse(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.create(999L, validRequest(), OWNER))
                    .isInstanceOf(CourseNotFoundException.class)
                    .hasFieldOrPropertyWithValue("status", HttpStatus.NOT_FOUND)
                    .hasFieldOrPropertyWithValue("code", "COURSE_NOT_FOUND");
        }

        @Test
        void questionWithNoCorrectOptionIsRejected() {
            CreateAssessmentRequest request = requestWith(new QuestionRequest("Pick one", QuestionType.SINGLE_CHOICE, 1L,
                    List.of(new OptionRequest("A", false), new OptionRequest("B", false))));

            assertInvalidQuestion(() -> service.create(COURSE_ID, request, OWNER), "Question 1");
        }

        @Test
        void questionWithTwoCorrectOptionsIsRejected() {
            CreateAssessmentRequest request = requestWith(
                    new QuestionRequest("Fine", QuestionType.SINGLE_CHOICE, 1L,
                            List.of(new OptionRequest("A", true), new OptionRequest("B", false))),
                    new QuestionRequest("Two right answers", QuestionType.SINGLE_CHOICE, 1L,
                            List.of(new OptionRequest("A", true), new OptionRequest("B", true))));

            assertInvalidQuestion(() -> service.create(COURSE_ID, request, OWNER), "Question 2");
        }

        @Test
        void trueFalseQuestionMustHaveExactlyTwoOptions() {
            CreateAssessmentRequest request = requestWith(new QuestionRequest("Is it?", QuestionType.TRUE_FALSE, 1L,
                    List.of(new OptionRequest("True", true), new OptionRequest("False", false), new OptionRequest("Maybe", false))));

            assertInvalidQuestion(() -> service.create(COURSE_ID, request, OWNER), "Question 1");
        }
    }

    // ---------------------------------------------------------------- edit a DRAFT (step 2b)

    @Nested
    class UpdateDraft {

        @Test
        void courseTrainerReplacesTitleSettingsAndAllQuestionsOfADraft() {
            Assessment draft = savedQuiz(AssessmentStatus.DRAFT);
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(draft));
            CreateAssessmentRequest edited = new CreateAssessmentRequest("Java Quiz v2", "Updated", 80L, 2L, 30L, null,
                    List.of(new QuestionRequest("Is Java compiled to bytecode?", QuestionType.TRUE_FALSE, 4L,
                            List.of(new OptionRequest("True", true), new OptionRequest("False", false)))));

            AssessmentResponse response = service.updateDraft(QUIZ_ID, edited, OWNER);

            assertThat(response.title()).isEqualTo("Java Quiz v2");
            assertThat(response.passingScore()).isEqualTo(80L);
            assertThat(response.maxAttempts()).isEqualTo(2L);
            assertThat(response.timeLimitMinutes()).isEqualTo(30L);
            assertThat(response.questions()).extracting(AssessmentResponse.QuestionView::prompt)
                    .containsExactly("Is Java compiled to bytecode?");
            assertThat(response.totalPoints()).isEqualTo(4L);
            assertThat(draft.getUpdatedBy()).isEqualTo(OWNER.userId());
            // Old questions must be deleted (flushed) before the new ones are inserted - see AssessmentRepositoryTest.
            verify(assessmentRepository).flush();
        }

        @ParameterizedTest
        @EnumSource(value = AssessmentStatus.class, names = {"PUBLISHED", "CLOSED", "ARCHIVED"})
        void questionsCannotBeChangedOnceTheQuizIsPublished(AssessmentStatus status) {
            Assessment quiz = savedQuiz(status);
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(quiz));

            assertThatThrownBy(() -> service.updateDraft(QUIZ_ID, validRequest(), OWNER))
                    .isInstanceOf(AssessmentNotEditableException.class)
                    .hasFieldOrPropertyWithValue("status", HttpStatus.CONFLICT)
                    .hasFieldOrPropertyWithValue("code", "ASSESSMENT_NOT_EDITABLE");
            assertThat(quiz.getQuestions()).hasSize(2);
        }

        @Test
        void editedQuestionsFollowTheSameRules() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.DRAFT)));
            CreateAssessmentRequest noCorrect = requestWith(new QuestionRequest("Pick one", QuestionType.SINGLE_CHOICE, 1L,
                    List.of(new OptionRequest("A", false), new OptionRequest("B", false))));

            assertThatThrownBy(() -> service.updateDraft(QUIZ_ID, noCorrect, OWNER))
                    .isInstanceOf(InvalidQuestionException.class);
        }

        @Test
        void trainerOfAnotherCourseIsForbidden() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.DRAFT)));

            assertForbidden(() -> service.updateDraft(QUIZ_ID, validRequest(), OTHER_TRAINER), "NOT_COURSE_OWNER");
        }

        @Test
        void unknownOrDeletedQuizIsNotFound() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.empty());

            assertNotFound(() -> service.updateDraft(QUIZ_ID, validRequest(), OWNER));
        }
    }

    // ---------------------------------------------------------------- settings while live (step 2b)

    @Nested
    class UpdateSettings {

        @ParameterizedTest
        @EnumSource(value = AssessmentStatus.class, names = {"DRAFT", "PUBLISHED", "CLOSED"})
        void courseTrainerChangesAttemptsTimeLimitAndDueDateEvenWhilePublished(AssessmentStatus status) {
            Assessment quiz = savedQuiz(status);
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(quiz));
            OffsetDateTime newDue = NOW.plusDays(3);

            AssessmentResponse response = service.updateSettings(QUIZ_ID, new UpdateSettingsRequest(5L, 45L, newDue), OWNER);

            assertThat(response.maxAttempts()).isEqualTo(5L);
            assertThat(response.timeLimitMinutes()).isEqualTo(45L);
            assertThat(response.dueAt()).isEqualTo(newDue);
            assertThat(response.questions()).hasSize(2); // questions untouched
            assertThat(quiz.getUpdatedBy()).isEqualTo(OWNER.userId());
        }

        @Test
        void sendingNullClearsTheTimeLimitAndTheDueDate() {
            Assessment quiz = savedQuiz(AssessmentStatus.PUBLISHED);
            quiz.setTimeLimitMinutes(20L);
            quiz.setDueAt(NOW.plusDays(1));
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(quiz));

            AssessmentResponse response = service.updateSettings(QUIZ_ID, new UpdateSettingsRequest(3L, null, null), OWNER);

            assertThat(response.timeLimitMinutes()).isNull();
            assertThat(response.dueAt()).isNull();
        }

        @Test
        void loweringMaxAttemptsOnlyChangesTheSettingAndNeverTouchesAttempts() {
            Assessment quiz = savedQuiz(AssessmentStatus.PUBLISHED); // maxAttempts = 3
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(quiz));

            service.updateSettings(QUIZ_ID, new UpdateSettingsRequest(1L, null, null), OWNER);

            assertThat(quiz.getMaxAttempts()).isEqualTo(1L);
            // The service has no access to attempts at all here: nothing but the lookup happened.
            verify(assessmentRepository).findByIdAndActiveTrue(QUIZ_ID);
            verifyNoMoreInteractions(assessmentRepository);
        }

        @Test
        void archivedQuizCannotBeChanged() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.ARCHIVED)));

            assertThatThrownBy(() -> service.updateSettings(QUIZ_ID, new UpdateSettingsRequest(3L, null, null), OWNER))
                    .isInstanceOf(AssessmentNotEditableException.class);
        }

        @Test
        void dueDateInThePastIsRejected() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.PUBLISHED)));

            assertInvalidSettings(() -> service.updateSettings(QUIZ_ID,
                    new UpdateSettingsRequest(3L, null, NOW.minusDays(1)), OWNER));
        }

        @Test
        void learnerIsForbidden() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.PUBLISHED)));

            assertForbidden(() -> service.updateSettings(QUIZ_ID, new UpdateSettingsRequest(3L, null, null), LEARNER),
                    "NOT_COURSE_OWNER");
        }
    }

    // ---------------------------------------------------------------- publish

    @Nested
    class Publish {

        @Test
        void courseTrainerPublishesADraft() {
            Assessment draft = savedQuiz(AssessmentStatus.DRAFT);
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(draft));

            AssessmentResponse response = service.publish(QUIZ_ID, OWNER);

            assertThat(response.status()).isEqualTo(AssessmentStatus.PUBLISHED);
            assertThat(response.publishedAt()).isEqualTo(NOW);
            assertThat(response.acceptingAttempts()).isTrue();
            assertThat(draft.getUpdatedBy()).isEqualTo(OWNER.userId());
        }

        @Test
        void adminCanPublish() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.DRAFT)));

            assertThat(service.publish(QUIZ_ID, ADMIN).status()).isEqualTo(AssessmentStatus.PUBLISHED);
        }

        @ParameterizedTest
        @EnumSource(value = AssessmentStatus.class, names = {"PUBLISHED", "CLOSED", "ARCHIVED"})
        void onlyADraftCanBePublished(AssessmentStatus status) {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(status)));

            assertConflict(() -> service.publish(QUIZ_ID, OWNER));
        }

        @Test
        void aQuizWithoutQuestionsCannotBePublished() {
            Assessment empty = Assessment.builder().id(QUIZ_ID).courseId(COURSE_ID).title("Empty")
                    .passingScore(50L).maxAttempts(1L).build();
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(empty));

            assertConflict(() -> service.publish(QUIZ_ID, OWNER));
            assertThat(empty.getStatus()).isEqualTo(AssessmentStatus.DRAFT);
        }

        @Test
        void aQuizWhoseDueDateHasPassedCannotBePublished() {
            Assessment draft = savedQuiz(AssessmentStatus.DRAFT);
            draft.setDueAt(NOW.minusHours(1));
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(draft));

            assertConflict(() -> service.publish(QUIZ_ID, OWNER));
        }

        @Test
        void trainerOfAnotherCourseIsForbidden() {
            Assessment draft = savedQuiz(AssessmentStatus.DRAFT);
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(draft));

            assertForbidden(() -> service.publish(QUIZ_ID, OTHER_TRAINER), "NOT_COURSE_OWNER");
            assertThat(draft.getStatus()).isEqualTo(AssessmentStatus.DRAFT);
        }

        @Test
        void learnerIsForbidden() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.DRAFT)));

            assertForbidden(() -> service.publish(QUIZ_ID, LEARNER), "NOT_COURSE_OWNER");
        }

        @Test
        void unknownOrDeletedQuizIsNotFound() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.empty());

            assertNotFound(() -> service.publish(QUIZ_ID, OWNER));
        }
    }

    // ---------------------------------------------------------------- close / reopen / archive (step 2b)

    @Nested
    class CloseReopenArchive {

        @Test
        void courseTrainerClosesAPublishedQuiz() {
            Assessment quiz = savedQuiz(AssessmentStatus.PUBLISHED);
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(quiz));

            AssessmentResponse response = service.close(QUIZ_ID, OWNER);

            assertThat(response.status()).isEqualTo(AssessmentStatus.CLOSED);
            assertThat(response.acceptingAttempts()).isFalse();
            assertThat(quiz.getUpdatedBy()).isEqualTo(OWNER.userId());
        }

        @ParameterizedTest
        @EnumSource(value = AssessmentStatus.class, names = {"DRAFT", "CLOSED", "ARCHIVED"})
        void onlyAPublishedQuizCanBeClosed(AssessmentStatus status) {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(status)));

            assertConflict(() -> service.close(QUIZ_ID, OWNER));
        }

        @Test
        void courseTrainerReopensAClosedQuiz() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.CLOSED)));

            AssessmentResponse response = service.reopen(QUIZ_ID, OWNER);

            assertThat(response.status()).isEqualTo(AssessmentStatus.PUBLISHED);
            assertThat(response.acceptingAttempts()).isTrue();
        }

        @Test
        void reopeningWithADueDateInThePastIsAConflictUntilTheDateIsMoved() {
            Assessment closed = savedQuiz(AssessmentStatus.CLOSED);
            closed.setDueAt(NOW.minusDays(1));
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(closed));

            assertConflict(() -> service.reopen(QUIZ_ID, OWNER));
            assertThat(closed.getStatus()).isEqualTo(AssessmentStatus.CLOSED);
        }

        @ParameterizedTest
        @EnumSource(value = AssessmentStatus.class, names = {"DRAFT", "PUBLISHED", "ARCHIVED"})
        void onlyAClosedQuizCanBeReopened(AssessmentStatus status) {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(status)));

            assertConflict(() -> service.reopen(QUIZ_ID, OWNER));
        }

        @ParameterizedTest
        @EnumSource(value = AssessmentStatus.class, names = {"PUBLISHED", "CLOSED"})
        void courseTrainerArchivesAPublishedOrClosedQuiz(AssessmentStatus status) {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(status)));

            assertThat(service.archive(QUIZ_ID, OWNER).status()).isEqualTo(AssessmentStatus.ARCHIVED);
        }

        @ParameterizedTest
        @EnumSource(value = AssessmentStatus.class, names = {"DRAFT", "ARCHIVED"})
        void draftsAndArchivedQuizzesCannotBeArchived(AssessmentStatus status) {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(status)));

            assertConflict(() -> service.archive(QUIZ_ID, OWNER));
        }

        @Test
        void learnerCannotCloseReopenOrArchive() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.PUBLISHED)));

            assertForbidden(() -> service.close(QUIZ_ID, LEARNER), "NOT_COURSE_OWNER");
            assertForbidden(() -> service.reopen(QUIZ_ID, LEARNER), "NOT_COURSE_OWNER");
            assertForbidden(() -> service.archive(QUIZ_ID, LEARNER), "NOT_COURSE_OWNER");
        }
    }

    // ---------------------------------------------------------------- soft delete (step 2b)

    @Nested
    class Delete {

        @ParameterizedTest
        @EnumSource(AssessmentStatus.class)
        void courseTrainerSoftDeletesAQuizInAnyStatus(AssessmentStatus status) {
            Assessment quiz = savedQuiz(status);
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(quiz));

            service.delete(QUIZ_ID, OWNER);

            assertThat(quiz.isActive()).isFalse();           // hidden everywhere from now on
            assertThat(quiz.getStatus()).isEqualTo(status);  // nothing else changes; attempts stay in the database
            assertThat(quiz.getUpdatedBy()).isEqualTo(OWNER.userId());
            verify(assessmentRepository, never()).delete(any());
        }

        @Test
        void adminCanDelete() {
            Assessment quiz = savedQuiz(AssessmentStatus.PUBLISHED);
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(quiz));

            service.delete(QUIZ_ID, ADMIN);

            assertThat(quiz.isActive()).isFalse();
        }

        @Test
        void trainerOfAnotherCourseIsForbidden() {
            Assessment quiz = savedQuiz(AssessmentStatus.DRAFT);
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(quiz));

            assertForbidden(() -> service.delete(QUIZ_ID, OTHER_TRAINER), "NOT_COURSE_OWNER");
            assertThat(quiz.isActive()).isTrue();
        }

        @Test
        void alreadyDeletedQuizIsNotFound() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.empty());

            assertNotFound(() -> service.delete(QUIZ_ID, OWNER));
        }
    }

    // ---------------------------------------------------------------- list

    @Nested
    class ListForCourse {

        @Test
        void courseTrainerSeesAllActiveQuizzesIncludingDrafts() {
            when(assessmentRepository.findByCourseIdAndActiveTrueOrderByIdAsc(COURSE_ID))
                    .thenReturn(List.of(savedQuiz(AssessmentStatus.DRAFT), savedQuiz(AssessmentStatus.PUBLISHED)));

            List<AssessmentSummaryResponse> result = service.listForCourse(COURSE_ID, OWNER);

            assertThat(result).extracting(AssessmentSummaryResponse::status)
                    .containsExactly(AssessmentStatus.DRAFT, AssessmentStatus.PUBLISHED);
            assertThat(result.get(0).questionCount()).isEqualTo(2);
            assertThat(result.get(0).totalPoints()).isEqualTo(3L);
            assertThat(result).extracting(AssessmentSummaryResponse::acceptingAttempts).containsExactly(false, true);
        }

        @Test
        void adminSeesAllActiveQuizzes() {
            when(assessmentRepository.findByCourseIdAndActiveTrueOrderByIdAsc(COURSE_ID))
                    .thenReturn(List.of(savedQuiz(AssessmentStatus.DRAFT)));

            assertThat(service.listForCourse(COURSE_ID, ADMIN)).hasSize(1);
        }

        @Test
        void enrolledLearnerSeesPublishedAndClosedQuizzesOnly() {
            when(enrollmentGateway.isActivelyEnrolled(LEARNER.userId(), COURSE_ID)).thenReturn(true);
            when(assessmentRepository.findByCourseIdAndStatusInAndActiveTrueOrderByIdAsc(
                    COURSE_ID, Set.of(AssessmentStatus.PUBLISHED, AssessmentStatus.CLOSED)))
                    .thenReturn(List.of(savedQuiz(AssessmentStatus.PUBLISHED), savedQuiz(AssessmentStatus.CLOSED)));

            List<AssessmentSummaryResponse> result = service.listForCourse(COURSE_ID, LEARNER);

            assertThat(result).extracting(AssessmentSummaryResponse::status)
                    .containsExactly(AssessmentStatus.PUBLISHED, AssessmentStatus.CLOSED);
            assertThat(result).extracting(AssessmentSummaryResponse::acceptingAttempts).containsExactly(true, false);
            verify(assessmentRepository, never()).findByCourseIdAndActiveTrueOrderByIdAsc(any());
        }

        @Test
        void publishedQuizPastItsDueDateIsListedButNotAcceptingAttempts() {
            Assessment overdue = savedQuiz(AssessmentStatus.PUBLISHED);
            overdue.setDueAt(NOW.minusMinutes(1));
            when(enrollmentGateway.isActivelyEnrolled(LEARNER.userId(), COURSE_ID)).thenReturn(true);
            when(assessmentRepository.findByCourseIdAndStatusInAndActiveTrueOrderByIdAsc(any(), any()))
                    .thenReturn(List.of(overdue));

            assertThat(service.listForCourse(COURSE_ID, LEARNER).get(0).acceptingAttempts()).isFalse();
        }

        @Test
        void learnerWhoIsNotEnrolledIsForbidden() {
            when(enrollmentGateway.isActivelyEnrolled(LEARNER.userId(), COURSE_ID)).thenReturn(false);

            assertForbidden(() -> service.listForCourse(COURSE_ID, LEARNER), "NOT_ENROLLED");
        }

        @Test
        void trainerOfAnotherCourseIsForbidden() {
            assertForbidden(() -> service.listForCourse(COURSE_ID, OTHER_TRAINER), "NOT_COURSE_OWNER");
        }

        @Test
        void unknownCourseIsNotFound() {
            when(courseGateway.findCourse(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.listForCourse(999L, ADMIN)).isInstanceOf(CourseNotFoundException.class);
        }
    }

    // ---------------------------------------------------------------- view one

    @Nested
    class GetById {

        @Test
        void courseTrainerSeesTheCorrectAnswers() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.DRAFT)));

            AssessmentResponse response = service.getById(QUIZ_ID, OWNER);

            assertThat(response.questions().get(0).options())
                    .extracting(AssessmentResponse.OptionView::correct)
                    .containsExactly(true, false, false);
        }

        @Test
        void adminSeesTheCorrectAnswers() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.PUBLISHED)));

            assertThat(service.getById(QUIZ_ID, ADMIN).questions().get(1).options())
                    .extracting(AssessmentResponse.OptionView::correct)
                    .containsExactly(true, false);
        }

        @ParameterizedTest
        @EnumSource(value = AssessmentStatus.class, names = {"PUBLISHED", "CLOSED"})
        void enrolledLearnerSeesPublishedOrClosedQuizButNeverTheCorrectAnswers(AssessmentStatus status) {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(status)));
            when(enrollmentGateway.isActivelyEnrolled(LEARNER.userId(), COURSE_ID)).thenReturn(true);

            AssessmentResponse response = service.getById(QUIZ_ID, LEARNER);

            assertThat(response.questions()).hasSize(2);
            assertThat(response.questions())
                    .flatExtracting(AssessmentResponse.QuestionView::options)
                    .extracting(AssessmentResponse.OptionView::correct)
                    .containsOnlyNulls();
        }

        @Test
        void learnerSeesTheTimeLimitAndDueDate() {
            Assessment quiz = savedQuiz(AssessmentStatus.PUBLISHED);
            quiz.setTimeLimitMinutes(15L);
            quiz.setDueAt(NOW.plusDays(2));
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(quiz));
            when(enrollmentGateway.isActivelyEnrolled(LEARNER.userId(), COURSE_ID)).thenReturn(true);

            AssessmentResponse response = service.getById(QUIZ_ID, LEARNER);

            assertThat(response.timeLimitMinutes()).isEqualTo(15L);
            assertThat(response.dueAt()).isEqualTo(NOW.plusDays(2));
            assertThat(response.acceptingAttempts()).isTrue();
        }

        @ParameterizedTest
        @EnumSource(value = AssessmentStatus.class, names = {"DRAFT", "ARCHIVED"})
        void learnerGetsNotFoundForDraftOrArchivedSoTheyCannotDiscoverIt(AssessmentStatus status) {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(status)));
            when(enrollmentGateway.isActivelyEnrolled(LEARNER.userId(), COURSE_ID)).thenReturn(true);

            assertNotFound(() -> service.getById(QUIZ_ID, LEARNER));
        }

        @Test
        void learnerWhoIsNotEnrolledIsForbidden() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.PUBLISHED)));
            when(enrollmentGateway.isActivelyEnrolled(LEARNER.userId(), COURSE_ID)).thenReturn(false);

            assertForbidden(() -> service.getById(QUIZ_ID, LEARNER), "NOT_ENROLLED");
        }

        @Test
        void trainerOfAnotherCourseIsForbidden() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.PUBLISHED)));

            assertForbidden(() -> service.getById(QUIZ_ID, OTHER_TRAINER), "NOT_COURSE_OWNER");
        }

        @Test
        void unknownOrDeletedQuizIsNotFound() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.empty());

            assertNotFound(() -> service.getById(QUIZ_ID, ADMIN));
        }
    }

    // ---------------------------------------------------------------- helpers

    private void stubSaveAssigningId() {
        when(assessmentRepository.save(any(Assessment.class))).thenAnswer(call -> {
            Assessment toSave = call.getArgument(0);
            toSave.setId(QUIZ_ID);
            return toSave;
        });
    }

    private void assertInvalidQuestion(Runnable call, String expectedQuestionLabel) {
        assertThatThrownBy(call::run)
                .isInstanceOf(InvalidQuestionException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_REQUEST)
                .hasFieldOrPropertyWithValue("code", "INVALID_QUESTION")
                .hasMessageContaining(expectedQuestionLabel);
        verify(assessmentRepository, never()).save(any());
    }

    private static void assertInvalidSettings(Runnable call) {
        assertThatThrownBy(call::run)
                .isInstanceOf(InvalidSettingsException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_REQUEST)
                .hasFieldOrPropertyWithValue("code", "INVALID_SETTINGS");
    }

    private static void assertConflict(Runnable call) {
        assertThatThrownBy(call::run)
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.CONFLICT)
                .hasFieldOrPropertyWithValue("code", "INVALID_STATUS_TRANSITION");
    }

    private static void assertForbidden(Runnable call, String expectedCode) {
        assertThatThrownBy(call::run)
                .isInstanceOf(AssessmentAccessDeniedException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.FORBIDDEN)
                .hasFieldOrPropertyWithValue("code", expectedCode);
    }

    private static void assertNotFound(Runnable call) {
        assertThatThrownBy(call::run)
                .isInstanceOf(AssessmentNotFoundException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.NOT_FOUND)
                .hasFieldOrPropertyWithValue("code", "ASSESSMENT_NOT_FOUND");
    }

    /** The fixture quiz as if it had been loaded from the database (ids filled in). */
    private static Assessment savedQuiz(AssessmentStatus status) {
        Assessment quiz = AssessmentFixtures.javaQuiz(COURSE_ID, OWNER.userId());
        quiz.setId(QUIZ_ID);
        quiz.setStatus(status);
        long optionId = 20;
        for (int i = 0; i < quiz.getQuestions().size(); i++) {
            Question question = quiz.getQuestions().get(i);
            question.setId(10L + i);
            for (var option : question.getOptions()) {
                option.setId(optionId++);
            }
        }
        return quiz;
    }

    /** The same quiz as the fixture, as a trainer would send it (no time limit, no due date). */
    private static CreateAssessmentRequest validRequest() {
        return requestWithTiming(null, null);
    }

    private static CreateAssessmentRequest requestWithTiming(Long timeLimitMinutes, OffsetDateTime dueAt) {
        return new CreateAssessmentRequest("Java Basics Quiz", "Variables and types", 70L, 3L, timeLimitMinutes, dueAt,
                List.of(
                        new QuestionRequest("Which type holds whole numbers?", QuestionType.SINGLE_CHOICE, 2L, List.of(
                                new OptionRequest("int", true),
                                new OptionRequest("String", false),
                                new OptionRequest("boolean", false))),
                        new QuestionRequest("Java is statically typed.", QuestionType.TRUE_FALSE, 1L, List.of(
                                new OptionRequest("True", true),
                                new OptionRequest("False", false)))));
    }

    private static CreateAssessmentRequest requestWith(QuestionRequest... questions) {
        return new CreateAssessmentRequest("Java Basics Quiz", "Variables and types", 70L, 3L, null, null, List.of(questions));
    }
}
