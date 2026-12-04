package com.revature.lms.assessment.application.service;

import com.revature.lms.assessment.AssessmentFixtures;
import com.revature.lms.assessment.application.dto.AssessmentResponse;
import com.revature.lms.assessment.application.dto.AttemptResultResponse;
import com.revature.lms.assessment.application.dto.AttemptStartResponse;
import com.revature.lms.assessment.application.dto.SubmitAttemptRequest;
import com.revature.lms.assessment.application.dto.SubmitAttemptRequest.Answer;
import com.revature.lms.assessment.application.mapper.AssessmentMapper;
import com.revature.lms.assessment.application.mapper.AttemptMapper;
import com.revature.lms.assessment.application.service.CourseGateway.CourseSummary;
import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.entity.Attempt;
import com.revature.lms.assessment.domain.entity.AttemptAnswer;
import com.revature.lms.assessment.domain.entity.Question;
import com.revature.lms.assessment.domain.enums.AssessmentStatus;
import com.revature.lms.assessment.domain.enums.AttemptStatus;
import com.revature.lms.assessment.domain.enums.UserRole;
import com.revature.lms.assessment.exception.AssessmentAccessDeniedException;
import com.revature.lms.assessment.exception.AssessmentNotAcceptingAttemptsException;
import com.revature.lms.assessment.exception.AssessmentNotFoundException;
import com.revature.lms.assessment.exception.AttemptConflictException;
import com.revature.lms.assessment.exception.AttemptExpiredException;
import com.revature.lms.assessment.exception.AttemptNotFoundException;
import com.revature.lms.assessment.exception.AttemptNotInProgressException;
import com.revature.lms.assessment.exception.InvalidAnswerException;
import com.revature.lms.assessment.exception.MaxAttemptsReachedException;
import com.revature.lms.assessment.repository.AssessmentRepository;
import com.revature.lms.assessment.repository.AttemptRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for AttemptService: taking a quiz.
 *
 * An attempt has two phases, so the time limit can be enforced by the SERVER:
 *  1. start  - checks the learner may take the quiz now; records startedAt and deadlineAt.
 *  2. submit - checks the deadline, then grades and stores the answers.
 *
 * The sample quiz (AssessmentFixtures): Q1 id 10, 2 points, options 20 (correct), 21, 22;
 *                                        Q2 id 11, 1 point,  options 23 (correct), 24.
 * Total 3 points, pass mark 70%, max 3 attempts. The clock is fixed at 2026-12-03 10:00 UTC.
 */
@ExtendWith(MockitoExtension.class)
class AttemptServiceTest {

    private static final Long COURSE_ID = 100L;
    private static final Long QUIZ_ID = 50L;
    private static final Long ATTEMPT_ID = 900L;

    private static final Instant NOW_INSTANT = Instant.parse("2026-12-03T10:00:00Z");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(NOW_INSTANT, ZoneOffset.UTC);
    private static final Clock CLOCK = Clock.fixed(NOW_INSTANT, ZoneOffset.UTC);

    private static final CurrentUser OWNER = new CurrentUser(5L, UserRole.TRAINER);
    private static final CurrentUser OTHER_TRAINER = new CurrentUser(6L, UserRole.TRAINER);
    private static final CurrentUser LEARNER = new CurrentUser(7L, UserRole.LEARNER);
    private static final CurrentUser OTHER_LEARNER = new CurrentUser(8L, UserRole.LEARNER);
    private static final CurrentUser ADMIN = new CurrentUser(1L, UserRole.ADMIN);

    @Mock
    private AttemptRepository attemptRepository;

    @Mock
    private AssessmentRepository assessmentRepository;

    @Mock
    private CourseGateway courseGateway;

    @Mock
    private LearnerEnrollmentGateway enrollmentGateway;

    private AttemptService service;

    private Assessment quiz;

    @BeforeEach
    void setUp() {
        service = new AttemptService(attemptRepository, assessmentRepository, courseGateway, enrollmentGateway,
                new AssessmentMapper(CLOCK), new AttemptMapper(),
                new CodingGrader((language, code, inputs) -> {
                    throw new AssertionError("no coding questions in this quiz");
                }, new CodingSettings(true)), CLOCK);

        quiz = savedQuiz(AssessmentStatus.PUBLISHED);
        // "lenient" = these answers are available to every test, but a test that doesn't need them won't fail.
        lenient().when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(quiz));
        lenient().when(courseGateway.findCourse(COURSE_ID))
                .thenReturn(Optional.of(new CourseSummary(COURSE_ID, OWNER.userId(), "Java Fundamentals")));
        lenient().when(enrollmentGateway.isActivelyEnrolled(LEARNER.userId(), COURSE_ID)).thenReturn(true);
    }

    // ================================================================== 1. start

    @Nested
    class Start {

        @Test
        void enrolledLearnerStartsTheirFirstAttempt() {
            stubNoOpenAttemptAndAttemptsUsed(0);
            stubSaveAssigningId();

            AttemptStartResponse response = service.start(QUIZ_ID, LEARNER);

            assertThat(response.attemptId()).isEqualTo(ATTEMPT_ID);
            assertThat(response.attemptNumber()).isEqualTo(1L);
            assertThat(response.maxAttempts()).isEqualTo(3L);
            assertThat(response.startedAt()).isEqualTo(NOW);
            assertThat(response.deadlineAt()).isNull();     // this quiz has no time limit
            assertThat(response.resumed()).isFalse();

            ArgumentCaptor<Attempt> saved = ArgumentCaptor.forClass(Attempt.class);
            verify(attemptRepository).saveAndFlush(saved.capture());
            assertThat(saved.getValue().getStatus()).isEqualTo(AttemptStatus.IN_PROGRESS);
            assertThat(saved.getValue().getUserId()).isEqualTo(LEARNER.userId());
            assertThat(saved.getValue().getScore()).isNull();
        }

        @Test
        void theQuestionsComeWithTheAttemptButNeverTheCorrectAnswers() {
            stubNoOpenAttemptAndAttemptsUsed(0);
            stubSaveAssigningId();

            AttemptStartResponse response = service.start(QUIZ_ID, LEARNER);

            assertThat(response.assessment().questions()).hasSize(2);
            assertThat(response.assessment().questions())
                    .flatExtracting(AssessmentResponse.QuestionView::options)
                    .extracting(AssessmentResponse.OptionView::correct)
                    .containsOnlyNulls();
        }

        @Test
        void timeLimitSetsTheDeadlineFromTheServerClock() {
            quiz.setTimeLimitMinutes(15L);
            stubNoOpenAttemptAndAttemptsUsed(0);
            stubSaveAssigningId();

            AttemptStartResponse response = service.start(QUIZ_ID, LEARNER);

            assertThat(response.deadlineAt()).isEqualTo(NOW.plusMinutes(15));
        }

        @Test
        void secondAttemptGetsNumberTwo() {
            stubNoOpenAttemptAndAttemptsUsed(1);
            stubSaveAssigningId();

            assertThat(service.start(QUIZ_ID, LEARNER).attemptNumber()).isEqualTo(2L);
        }

        @Test
        void pressingStartAgainResumesTheOpenAttemptInsteadOfUsingAnotherOne() {
            Attempt open = inProgressAttempt(LEARNER, NOW.minusMinutes(3), NOW.plusMinutes(12));
            when(attemptRepository.findByAssessmentIdAndUserIdAndStatus(QUIZ_ID, LEARNER.userId(), AttemptStatus.IN_PROGRESS))
                    .thenReturn(Optional.of(open));

            AttemptStartResponse response = service.start(QUIZ_ID, LEARNER);

            assertThat(response.attemptId()).isEqualTo(ATTEMPT_ID);
            assertThat(response.resumed()).isTrue();
            assertThat(response.deadlineAt()).isEqualTo(NOW.plusMinutes(12));
            verify(attemptRepository, never()).saveAndFlush(any());
        }

        @Test
        void anOpenAttemptWhoseTimeRanOutIsExpiredAndANewOneStarts() {
            Attempt stale = inProgressAttempt(LEARNER, NOW.minusMinutes(30), NOW.minusMinutes(15));
            when(attemptRepository.findByAssessmentIdAndUserIdAndStatus(QUIZ_ID, LEARNER.userId(), AttemptStatus.IN_PROGRESS))
                    .thenReturn(Optional.of(stale));
            when(attemptRepository.countByAssessmentIdAndUserId(QUIZ_ID, LEARNER.userId())).thenReturn(1L);
            stubSaveAssigningId();

            AttemptStartResponse response = service.start(QUIZ_ID, LEARNER);

            assertThat(stale.getStatus()).isEqualTo(AttemptStatus.EXPIRED);   // the old one still counts as used
            assertThat(response.attemptNumber()).isEqualTo(2L);
            assertThat(response.resumed()).isFalse();
        }

        @Test
        void maxAttemptsReachedIsAConflict() {
            stubNoOpenAttemptAndAttemptsUsed(3);

            assertThatThrownBy(() -> service.start(QUIZ_ID, LEARNER))
                    .isInstanceOf(MaxAttemptsReachedException.class)
                    .hasFieldOrPropertyWithValue("status", HttpStatus.CONFLICT)
                    .hasFieldOrPropertyWithValue("code", "MAX_ATTEMPTS_REACHED");
            verify(attemptRepository, never()).saveAndFlush(any());
        }

        @Test
        void afterTheTrainerLowersMaxAttemptsNoNewAttemptsButOldOnesStay() {
            quiz.setMaxAttempts(1L);
            stubNoOpenAttemptAndAttemptsUsed(2);

            assertThatThrownBy(() -> service.start(QUIZ_ID, LEARNER)).isInstanceOf(MaxAttemptsReachedException.class);
            verify(attemptRepository, never()).delete(any());
        }

        @Test
        void closedQuizDoesNotAcceptNewAttempts() {
            quiz.setStatus(AssessmentStatus.CLOSED);
            when(attemptRepository.findByAssessmentIdAndUserIdAndStatus(QUIZ_ID, LEARNER.userId(), AttemptStatus.IN_PROGRESS))
                    .thenReturn(Optional.empty());

            assertNotAccepting(() -> service.start(QUIZ_ID, LEARNER));
        }

        @Test
        void publishedQuizPastItsDueDateDoesNotAcceptNewAttempts() {
            quiz.setDueAt(NOW.minusMinutes(1));
            when(attemptRepository.findByAssessmentIdAndUserIdAndStatus(QUIZ_ID, LEARNER.userId(), AttemptStatus.IN_PROGRESS))
                    .thenReturn(Optional.empty());

            assertNotAccepting(() -> service.start(QUIZ_ID, LEARNER));
        }

        @ParameterizedTest
        @EnumSource(value = AssessmentStatus.class, names = {"DRAFT", "ARCHIVED"})
        void draftOrArchivedQuizIsNotFoundForLearners(AssessmentStatus status) {
            quiz.setStatus(status);

            assertThatThrownBy(() -> service.start(QUIZ_ID, LEARNER)).isInstanceOf(AssessmentNotFoundException.class);
        }

        @Test
        void learnerWhoIsNotEnrolledIsForbidden() {
            when(enrollmentGateway.isActivelyEnrolled(OTHER_LEARNER.userId(), COURSE_ID)).thenReturn(false);

            assertForbidden(() -> service.start(QUIZ_ID, OTHER_LEARNER), "NOT_ENROLLED");
        }

        @Test
        void trainersAndAdminsCannotTakeQuizzes() {
            assertForbidden(() -> service.start(QUIZ_ID, OWNER), "LEARNERS_ONLY");
            assertForbidden(() -> service.start(QUIZ_ID, ADMIN), "LEARNERS_ONLY");
        }

        @Test
        void unknownQuizIsNotFound() {
            when(assessmentRepository.findByIdAndActiveTrue(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.start(404L, LEARNER)).isInstanceOf(AssessmentNotFoundException.class);
        }

        @Test
        void twoStartsAtTheSameMomentAreStoppedByTheDatabaseAndReportedAsAConflict() {
            stubNoOpenAttemptAndAttemptsUsed(0);
            // The other request won the race: the unique index / unique attempt number rejects this insert.
            when(attemptRepository.saveAndFlush(any(Attempt.class)))
                    .thenThrow(new DataIntegrityViolationException("uq_attempt_one_in_progress"));

            assertThatThrownBy(() -> service.start(QUIZ_ID, LEARNER))
                    .isInstanceOf(AttemptConflictException.class)
                    .hasFieldOrPropertyWithValue("status", HttpStatus.CONFLICT)
                    .hasFieldOrPropertyWithValue("code", "ATTEMPT_CONFLICT");
        }

        private void assertNotAccepting(Runnable call) {
            assertThatThrownBy(call::run)
                    .isInstanceOf(AssessmentNotAcceptingAttemptsException.class)
                    .hasFieldOrPropertyWithValue("status", HttpStatus.CONFLICT)
                    .hasFieldOrPropertyWithValue("code", "ASSESSMENT_NOT_ACCEPTING_ATTEMPTS");
            verify(attemptRepository, never()).saveAndFlush(any());
        }
    }

    // ================================================================== 2. submit

    @Nested
    class Submit {

        @Test
        void allCorrectAnswersScore100AndPass() {
            Attempt attempt = givenOpenAttempt(null);

            AttemptResultResponse result = service.submit(ATTEMPT_ID, answers(10, 20, 11, 23), LEARNER);

            assertThat(result.status()).isEqualTo(AttemptStatus.SUBMITTED);
            assertThat(result.score()).isEqualTo(100L);
            assertThat(result.earnedPoints()).isEqualTo(3L);
            assertThat(result.totalPoints()).isEqualTo(3L);
            assertThat(result.passingScore()).isEqualTo(70L);
            assertThat(result.passed()).isTrue();
            assertThat(result.submittedAt()).isEqualTo(NOW);
            assertThat(attempt.getStatus()).isEqualTo(AttemptStatus.SUBMITTED);
            assertThat(attempt.getAnswers()).extracting(AttemptAnswer::isCorrect).containsExactly(true, true);
            assertThat(attempt.getAnswers()).extracting(AttemptAnswer::getPointsAwarded).containsExactly(2L, 1L);
        }

        @Test
        void wrongAnswerEarnsNoPointsAndBelowThePassMarkFails() {
            givenOpenAttempt(null);

            AttemptResultResponse result = service.submit(ATTEMPT_ID, answers(10, 21, 11, 23), LEARNER);

            assertThat(result.earnedPoints()).isEqualTo(1L);
            assertThat(result.score()).isEqualTo(33L);
            assertThat(result.passed()).isFalse();
            assertThat(result.answers())
                    .extracting(AttemptResultResponse.AnswerResult::questionId, AttemptResultResponse.AnswerResult::correct)
                    .containsExactly(org.assertj.core.groups.Tuple.tuple(10L, false), org.assertj.core.groups.Tuple.tuple(11L, true));
        }

        @Test
        void unansweredQuestionsScoreZero() {
            Attempt attempt = givenOpenAttempt(null);

            AttemptResultResponse result = service.submit(ATTEMPT_ID, answers(10, 20), LEARNER);

            assertThat(result.earnedPoints()).isEqualTo(2L);
            assertThat(result.totalPoints()).isEqualTo(3L);
            assertThat(result.score()).isEqualTo(66L);
            assertThat(attempt.getAnswers()).hasSize(1);
        }

        @Test
        void submittingNoAnswersAtAllIsAllowedAndScoresZero() {
            givenOpenAttempt(null);

            AttemptResultResponse result = service.submit(ATTEMPT_ID, new SubmitAttemptRequest(List.of()), LEARNER);

            assertThat(result.score()).isZero();
            assertThat(result.passed()).isFalse();
        }

        @Test
        void theResultSaysWhetherEachAnswerWasRightButNeverRevealsTheCorrectOption() {
            givenOpenAttempt(null);

            AttemptResultResponse result = service.submit(ATTEMPT_ID, answers(10, 21), LEARNER);

            // Only the learner's own choice (21) and right/wrong - there is no field for "the correct option was 20".
            assertThat(result.answers()).singleElement().satisfies(answer -> {
                assertThat(answer.selectedOptionId()).isEqualTo(21L);
                assertThat(answer.correct()).isFalse();
            });
            // code / testsPassed / testsTotal are only for CODING answers (the learner's own code + counts).
            assertThat(Arrays.stream(AttemptResultResponse.AnswerResult.class.getRecordComponents())
                    .map(java.lang.reflect.RecordComponent::getName))
                    .containsExactly("questionId", "selectedOptionId", "correct", "pointsAwarded",
                            "code", "testsPassed", "testsTotal");
            assertThat(result.answers().getFirst().code()).isNull();
        }

        @Test
        void submittingWithinTheGracePeriodAfterTheDeadlineIsAccepted() {
            // 30 seconds of grace for network delay: deadline was 29 seconds ago.
            givenOpenAttempt(NOW.minusSeconds(29));

            assertThat(service.submit(ATTEMPT_ID, answers(10, 20, 11, 23), LEARNER).status())
                    .isEqualTo(AttemptStatus.SUBMITTED);
        }

        @Test
        void submittingAfterTheDeadlineIsRejectedAndTheAttemptIsMarkedExpired() {
            Attempt attempt = givenOpenAttempt(NOW.minusSeconds(31));

            assertThatThrownBy(() -> service.submit(ATTEMPT_ID, answers(10, 20, 11, 23), LEARNER))
                    .isInstanceOf(AttemptExpiredException.class)
                    .hasFieldOrPropertyWithValue("status", HttpStatus.CONFLICT)
                    .hasFieldOrPropertyWithValue("code", "ATTEMPT_TIME_EXPIRED");
            assertThat(attempt.getStatus()).isEqualTo(AttemptStatus.EXPIRED);
            assertThat(attempt.getScore()).isNull();
            assertThat(attempt.getAnswers()).isEmpty();
        }

        @Test
        void theExpiredMarkIsSavedEvenThoughAnErrorIsReturned() throws NoSuchMethodException {
            // Normally an exception rolls the transaction back, which would undo "EXPIRED".
            // noRollbackFor keeps it. (The integration test in step 5 checks this against a real database.)
            Transactional tx = AttemptService.class
                    .getMethod("submit", Long.class, SubmitAttemptRequest.class, CurrentUser.class)
                    .getAnnotation(Transactional.class);

            assertThat(tx).isNotNull();
            assertThat(tx.noRollbackFor()).contains(AttemptExpiredException.class);
        }

        @Test
        void questionFromAnotherQuizIsRejected() {
            Attempt attempt = givenOpenAttempt(null);

            assertInvalidAnswer(() -> service.submit(ATTEMPT_ID, answers(999, 20), LEARNER), attempt);
        }

        @Test
        void optionThatBelongsToAnotherQuestionIsRejected() {
            Attempt attempt = givenOpenAttempt(null);

            assertInvalidAnswer(() -> service.submit(ATTEMPT_ID, answers(10, 23), LEARNER), attempt);
        }

        @Test
        void answeringTheSameQuestionTwiceIsRejected() {
            Attempt attempt = givenOpenAttempt(null);

            assertInvalidAnswer(() -> service.submit(ATTEMPT_ID, answers(10, 20, 10, 21), LEARNER), attempt);
        }

        @ParameterizedTest
        @EnumSource(value = AttemptStatus.class, names = {"SUBMITTED", "EXPIRED"})
        void anAttemptCanOnlyBeSubmittedOnce(AttemptStatus status) {
            Attempt done = givenOpenAttempt(null);
            done.setStatus(status);

            assertThatThrownBy(() -> service.submit(ATTEMPT_ID, answers(10, 20), LEARNER))
                    .isInstanceOf(AttemptNotInProgressException.class)
                    .hasFieldOrPropertyWithValue("status", HttpStatus.CONFLICT)
                    .hasFieldOrPropertyWithValue("code", "ATTEMPT_NOT_IN_PROGRESS");
        }

        @Test
        void anotherLearnerCannotSubmitMyAttempt() {
            givenOpenAttempt(null);

            assertForbidden(() -> service.submit(ATTEMPT_ID, answers(10, 20), OTHER_LEARNER), "NOT_ATTEMPT_OWNER");
        }

        @Test
        void trainersCannotSubmitAttempts() {
            assertForbidden(() -> service.submit(ATTEMPT_ID, answers(10, 20), OWNER), "LEARNERS_ONLY");
        }

        @Test
        void unknownAttemptIsNotFound() {
            when(attemptRepository.findById(ATTEMPT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.submit(ATTEMPT_ID, answers(10, 20), LEARNER))
                    .isInstanceOf(AttemptNotFoundException.class)
                    .hasFieldOrPropertyWithValue("status", HttpStatus.NOT_FOUND)
                    .hasFieldOrPropertyWithValue("code", "ATTEMPT_NOT_FOUND");
        }

        private void assertInvalidAnswer(Runnable call, Attempt attempt) {
            assertThatThrownBy(call::run)
                    .isInstanceOf(InvalidAnswerException.class)
                    .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_REQUEST)
                    .hasFieldOrPropertyWithValue("code", "INVALID_ANSWER");
            assertThat(attempt.getStatus()).isEqualTo(AttemptStatus.IN_PROGRESS);  // nothing was graded
            assertThat(attempt.getAnswers()).isEmpty();
        }
    }

    // ================================================================== 3. my history

    @Nested
    class MyAttempts {

        @ParameterizedTest
        @EnumSource(value = AssessmentStatus.class, names = {"PUBLISHED", "CLOSED"})
        void learnerSeesTheirOwnAttemptsInOrder(AssessmentStatus status) {
            quiz.setStatus(status);
            when(attemptRepository.findByAssessmentIdAndUserIdOrderByAttemptNumberAsc(QUIZ_ID, LEARNER.userId()))
                    .thenReturn(List.of(submittedAttempt(1), submittedAttempt(2)));

            List<AttemptResultResponse> history = service.myAttempts(QUIZ_ID, LEARNER);

            assertThat(history).extracting(AttemptResultResponse::attemptNumber).containsExactly(1L, 2L);
            assertThat(history).allSatisfy(a -> assertThat(a.userId()).isEqualTo(LEARNER.userId()));
        }

        @ParameterizedTest
        @EnumSource(value = AssessmentStatus.class, names = {"DRAFT", "ARCHIVED"})
        void draftOrArchivedQuizIsNotFound(AssessmentStatus status) {
            quiz.setStatus(status);

            assertThatThrownBy(() -> service.myAttempts(QUIZ_ID, LEARNER)).isInstanceOf(AssessmentNotFoundException.class);
        }

        @Test
        void learnerWhoIsNotEnrolledIsForbidden() {
            when(enrollmentGateway.isActivelyEnrolled(OTHER_LEARNER.userId(), COURSE_ID)).thenReturn(false);

            assertForbidden(() -> service.myAttempts(QUIZ_ID, OTHER_LEARNER), "NOT_ENROLLED");
        }

        @Test
        void trainersUseTheTrainerViewInstead() {
            assertForbidden(() -> service.myAttempts(QUIZ_ID, OWNER), "LEARNERS_ONLY");
        }
    }

    // ================================================================== 4. one attempt

    @Nested
    class GetAttempt {

        @Test
        void learnerSeesTheirOwnAttempt() {
            when(attemptRepository.findById(ATTEMPT_ID)).thenReturn(Optional.of(submittedAttempt(1)));

            AttemptResultResponse result = service.getAttempt(ATTEMPT_ID, LEARNER);

            assertThat(result.attemptId()).isEqualTo(ATTEMPT_ID);
            assertThat(result.passed()).isFalse();
        }

        @Test
        void courseTrainerAndAdminCanSeeAnyAttemptOfTheirCourse() {
            when(attemptRepository.findById(ATTEMPT_ID)).thenReturn(Optional.of(submittedAttempt(1)));

            assertThat(service.getAttempt(ATTEMPT_ID, OWNER).userId()).isEqualTo(LEARNER.userId());
            assertThat(service.getAttempt(ATTEMPT_ID, ADMIN).userId()).isEqualTo(LEARNER.userId());
        }

        @Test
        void anotherLearnerIsForbidden() {
            when(attemptRepository.findById(ATTEMPT_ID)).thenReturn(Optional.of(submittedAttempt(1)));

            assertForbidden(() -> service.getAttempt(ATTEMPT_ID, OTHER_LEARNER), "NOT_ATTEMPT_OWNER");
        }

        @Test
        void trainerOfAnotherCourseIsForbidden() {
            when(attemptRepository.findById(ATTEMPT_ID)).thenReturn(Optional.of(submittedAttempt(1)));

            assertForbidden(() -> service.getAttempt(ATTEMPT_ID, OTHER_TRAINER), "NOT_COURSE_OWNER");
        }

        @Test
        void unknownAttemptIsNotFound() {
            when(attemptRepository.findById(ATTEMPT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getAttempt(ATTEMPT_ID, ADMIN)).isInstanceOf(AttemptNotFoundException.class);
        }
    }

    // ================================================================== 5. trainer view

    @Nested
    class AttemptsForAssessment {

        @Test
        void courseTrainerSeesEveryLearnersAttemptsOnePageAtATime() {
            PageRequest page = PageRequest.of(0, 20);
            when(attemptRepository.findByAssessmentIdOrderBySubmittedAtDesc(QUIZ_ID, page))
                    .thenReturn(new PageImpl<>(List.of(submittedAttempt(1)), page, 1));

            Page<AttemptResultResponse> result = service.attemptsForAssessment(QUIZ_ID, page, OWNER);

            assertThat(result.getTotalElements()).isEqualTo(1);
            assertThat(result.getContent().get(0).userId()).isEqualTo(LEARNER.userId());
        }

        @Test
        void adminCanSeeThemToo() {
            PageRequest page = PageRequest.of(0, 20);
            when(attemptRepository.findByAssessmentIdOrderBySubmittedAtDesc(QUIZ_ID, page)).thenReturn(Page.empty(page));

            assertThat(service.attemptsForAssessment(QUIZ_ID, page, ADMIN)).isEmpty();
        }

        @Test
        void learnersAndOtherTrainersAreForbidden() {
            assertForbidden(() -> service.attemptsForAssessment(QUIZ_ID, PageRequest.of(0, 20), LEARNER), "NOT_COURSE_OWNER");
            assertForbidden(() -> service.attemptsForAssessment(QUIZ_ID, PageRequest.of(0, 20), OTHER_TRAINER), "NOT_COURSE_OWNER");
        }

        @Test
        void unknownQuizIsNotFound() {
            when(assessmentRepository.findByIdAndActiveTrue(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.attemptsForAssessment(404L, PageRequest.of(0, 20), OWNER))
                    .isInstanceOf(AssessmentNotFoundException.class);
        }
    }

    // ================================================================== helpers

    private void stubNoOpenAttemptAndAttemptsUsed(long used) {
        when(attemptRepository.findByAssessmentIdAndUserIdAndStatus(QUIZ_ID, LEARNER.userId(), AttemptStatus.IN_PROGRESS))
                .thenReturn(Optional.empty());
        when(attemptRepository.countByAssessmentIdAndUserId(QUIZ_ID, LEARNER.userId())).thenReturn(used);
    }

    private void stubSaveAssigningId() {
        when(attemptRepository.saveAndFlush(any(Attempt.class))).thenAnswer(call -> {
            Attempt toSave = call.getArgument(0);
            toSave.setId(ATTEMPT_ID);
            return toSave;
        });
    }

    /** An IN_PROGRESS attempt by LEARNER, started 5 minutes ago, returned by findById. */
    private Attempt givenOpenAttempt(OffsetDateTime deadlineAt) {
        Attempt attempt = inProgressAttempt(LEARNER, NOW.minusMinutes(5), deadlineAt);
        when(attemptRepository.findById(ATTEMPT_ID)).thenReturn(Optional.of(attempt));
        return attempt;
    }

    private Attempt inProgressAttempt(CurrentUser learner, OffsetDateTime startedAt, OffsetDateTime deadlineAt) {
        Attempt attempt = AssessmentFixtures.inProgressAttempt(quiz, learner.userId(), 1, startedAt, deadlineAt);
        attempt.setId(ATTEMPT_ID);
        return attempt;
    }

    /** A graded attempt by LEARNER (2 of 3 points, 66%, failed). */
    private Attempt submittedAttempt(long number) {
        Attempt attempt = AssessmentFixtures.attempt(quiz, LEARNER.userId(), number, NOW.minusDays(1));
        attempt.setId(number == 1 ? ATTEMPT_ID : ATTEMPT_ID + number);
        attempt.setScore(66L);
        return attempt;
    }

    /** answers(questionId, optionId, questionId, optionId, ...) */
    private static SubmitAttemptRequest answers(long... questionAndOptionIds) {
        List<Answer> list = new java.util.ArrayList<>();
        for (int i = 0; i < questionAndOptionIds.length; i += 2) {
            list.add(new Answer(questionAndOptionIds[i], questionAndOptionIds[i + 1]));
        }
        return new SubmitAttemptRequest(list);
    }

    private static void assertForbidden(Runnable call, String expectedCode) {
        assertThatThrownBy(call::run)
                .isInstanceOf(AssessmentAccessDeniedException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.FORBIDDEN)
                .hasFieldOrPropertyWithValue("code", expectedCode);
    }

    /** The fixture quiz as if loaded from the database: Q1 id 10 (options 20-22), Q2 id 11 (options 23-24). */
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
}
