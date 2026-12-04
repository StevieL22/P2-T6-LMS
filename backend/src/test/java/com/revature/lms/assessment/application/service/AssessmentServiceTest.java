package com.revature.lms.assessment.application.service;

import com.revature.lms.assessment.AssessmentFixtures;
import com.revature.lms.assessment.application.dto.AssessmentResponse;
import com.revature.lms.assessment.application.dto.AssessmentSummaryResponse;
import com.revature.lms.assessment.application.dto.CreateAssessmentRequest;
import com.revature.lms.assessment.application.dto.OptionRequest;
import com.revature.lms.assessment.application.dto.QuestionRequest;
import com.revature.lms.assessment.application.mapper.AssessmentMapper;
import com.revature.lms.assessment.application.service.CourseGateway.CourseSummary;
import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.entity.Question;
import com.revature.lms.assessment.domain.enums.AssessmentStatus;
import com.revature.lms.assessment.domain.enums.QuestionType;
import com.revature.lms.assessment.domain.enums.UserRole;
import com.revature.lms.assessment.exception.AssessmentAccessDeniedException;
import com.revature.lms.assessment.exception.AssessmentNotFoundException;
import com.revature.lms.assessment.exception.CourseNotFoundException;
import com.revature.lms.assessment.exception.InvalidQuestionException;
import com.revature.lms.assessment.exception.InvalidStatusTransitionException;
import com.revature.lms.assessment.repository.AssessmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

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
 * Unit tests for AssessmentService: the quiz rules, tested without a database or web layer.
 * The repository and the two gateways are Mockito mocks, so each test decides exactly what
 * "the database" and "the other modules" answer.
 */
@ExtendWith(MockitoExtension.class)
class AssessmentServiceTest {

    private static final Long COURSE_ID = 100L;
    private static final Long QUIZ_ID = 50L;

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
        // The mapper is a real object: it has no dependencies, and testing through it
        // proves what the API will really return (e.g. no correct answers for learners).
        service = new AssessmentService(assessmentRepository, courseGateway, enrollmentGateway, new AssessmentMapper());
        lenient().when(courseGateway.findCourse(COURSE_ID))
                .thenReturn(Optional.of(new CourseSummary(COURSE_ID, OWNER.userId(), "Java Fundamentals")));
    }

    // ---------------------------------------------------------------- create

    @Nested
    class Create {

        @Test
        void courseTrainerCreatesDraftQuizWithQuestionsAndOptions() {
            when(assessmentRepository.save(any(Assessment.class))).thenAnswer(call -> {
                Assessment toSave = call.getArgument(0);
                toSave.setId(QUIZ_ID);
                return toSave;
            });

            AssessmentResponse response = service.create(COURSE_ID, validRequest(), OWNER);

            assertThat(response.id()).isEqualTo(QUIZ_ID);
            assertThat(response.courseId()).isEqualTo(COURSE_ID);
            assertThat(response.status()).isEqualTo(AssessmentStatus.DRAFT);
            assertThat(response.totalPoints()).isEqualTo(3L);
            assertThat(response.questions()).extracting(AssessmentResponse.QuestionView::position).containsExactly(1L, 2L);
            assertThat(response.questions().get(0).options())
                    .extracting(AssessmentResponse.OptionView::text, AssessmentResponse.OptionView::correct)
                    .containsExactly(
                            org.assertj.core.groups.Tuple.tuple("int", true),
                            org.assertj.core.groups.Tuple.tuple("String", false),
                            org.assertj.core.groups.Tuple.tuple("boolean", false));

            ArgumentCaptor<Assessment> saved = ArgumentCaptor.forClass(Assessment.class);
            verify(assessmentRepository).save(saved.capture());
            assertThat(saved.getValue().getCreatedBy()).isEqualTo(OWNER.userId());
            assertThat(saved.getValue().getUpdatedBy()).isEqualTo(OWNER.userId());
            assertThat(saved.getValue().getQuestions().get(1).getQuestionType()).isEqualTo(QuestionType.TRUE_FALSE);
        }

        @Test
        void adminCanCreateAQuizInAnyCourse() {
            when(assessmentRepository.save(any(Assessment.class))).thenAnswer(call -> call.getArgument(0));

            AssessmentResponse response = service.create(COURSE_ID, validRequest(), ADMIN);

            assertThat(response.status()).isEqualTo(AssessmentStatus.DRAFT);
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

        private void assertInvalidQuestion(Runnable call, String expectedQuestionLabel) {
            assertThatThrownBy(call::run)
                    .isInstanceOf(InvalidQuestionException.class)
                    .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_REQUEST)
                    .hasFieldOrPropertyWithValue("code", "INVALID_QUESTION")
                    .hasMessageContaining(expectedQuestionLabel);
            verify(assessmentRepository, never()).save(any());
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
            assertThat(response.publishedAt()).isNotNull();
            assertThat(draft.getStatus()).isEqualTo(AssessmentStatus.PUBLISHED);
            assertThat(draft.getUpdatedBy()).isEqualTo(OWNER.userId());
        }

        @Test
        void adminCanPublish() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.DRAFT)));

            assertThat(service.publish(QUIZ_ID, ADMIN).status()).isEqualTo(AssessmentStatus.PUBLISHED);
        }

        @Test
        void publishingAnAlreadyPublishedQuizIsAConflict() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.PUBLISHED)));

            assertConflict(() -> service.publish(QUIZ_ID, OWNER));
        }

        @Test
        void publishingAnArchivedQuizIsAConflict() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.ARCHIVED)));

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

        private void assertConflict(Runnable call) {
            assertThatThrownBy(call::run)
                    .isInstanceOf(InvalidStatusTransitionException.class)
                    .hasFieldOrPropertyWithValue("status", HttpStatus.CONFLICT)
                    .hasFieldOrPropertyWithValue("code", "INVALID_STATUS_TRANSITION");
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
        }

        @Test
        void adminSeesAllActiveQuizzes() {
            when(assessmentRepository.findByCourseIdAndActiveTrueOrderByIdAsc(COURSE_ID))
                    .thenReturn(List.of(savedQuiz(AssessmentStatus.DRAFT)));

            assertThat(service.listForCourse(COURSE_ID, ADMIN)).hasSize(1);
        }

        @Test
        void enrolledLearnerSeesOnlyPublishedQuizzes() {
            when(enrollmentGateway.isActivelyEnrolled(LEARNER.userId(), COURSE_ID)).thenReturn(true);
            when(assessmentRepository.findByCourseIdAndStatusAndActiveTrueOrderByIdAsc(COURSE_ID, AssessmentStatus.PUBLISHED))
                    .thenReturn(List.of(savedQuiz(AssessmentStatus.PUBLISHED)));

            List<AssessmentSummaryResponse> result = service.listForCourse(COURSE_ID, LEARNER);

            assertThat(result).extracting(AssessmentSummaryResponse::status).containsExactly(AssessmentStatus.PUBLISHED);
            verify(assessmentRepository, never()).findByCourseIdAndActiveTrueOrderByIdAsc(any());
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

        @Test
        void enrolledLearnerSeesThePublishedQuizButNeverTheCorrectAnswers() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.PUBLISHED)));
            when(enrollmentGateway.isActivelyEnrolled(LEARNER.userId(), COURSE_ID)).thenReturn(true);

            AssessmentResponse response = service.getById(QUIZ_ID, LEARNER);

            assertThat(response.questions()).hasSize(2);
            assertThat(response.questions())
                    .flatExtracting(AssessmentResponse.QuestionView::options)
                    .extracting(AssessmentResponse.OptionView::correct)
                    .containsOnlyNulls();
        }

        @Test
        void learnerGetsNotFoundForADraftSoTheyCannotDiscoverIt() {
            when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(savedQuiz(AssessmentStatus.DRAFT)));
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

    /** The same quiz as the fixture, as a trainer would send it. */
    private static CreateAssessmentRequest validRequest() {
        return requestWith(
                new QuestionRequest("Which type holds whole numbers?", QuestionType.SINGLE_CHOICE, 2L, List.of(
                        new OptionRequest("int", true),
                        new OptionRequest("String", false),
                        new OptionRequest("boolean", false))),
                new QuestionRequest("Java is statically typed.", QuestionType.TRUE_FALSE, 1L, List.of(
                        new OptionRequest("True", true),
                        new OptionRequest("False", false))));
    }

    private static CreateAssessmentRequest requestWith(QuestionRequest... questions) {
        return new CreateAssessmentRequest("Java Basics Quiz", "Variables and types", 70L, 3L, List.of(questions));
    }
}
