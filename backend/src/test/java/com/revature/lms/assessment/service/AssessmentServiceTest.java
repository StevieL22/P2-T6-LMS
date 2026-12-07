package com.revature.lms.assessment.service;

import com.revature.lms.assessment.domain.Assessment;
import com.revature.lms.assessment.domain.AssessmentStatus;
import com.revature.lms.assessment.domain.Attempt;
import com.revature.lms.assessment.domain.Question;
import com.revature.lms.assessment.domain.QuestionOption;
import com.revature.lms.assessment.domain.QuestionType;
import com.revature.lms.assessment.dto.AssessmentDtos.AnswerRequest;
import com.revature.lms.assessment.dto.AssessmentDtos.AssessmentResponse;
import com.revature.lms.assessment.dto.AssessmentDtos.AssessmentSummaryResponse;
import com.revature.lms.assessment.dto.AssessmentDtos.AttemptResultResponse;
import com.revature.lms.assessment.dto.AssessmentDtos.CreateAssessmentRequest;
import com.revature.lms.assessment.dto.AssessmentDtos.OptionRequest;
import com.revature.lms.assessment.dto.AssessmentDtos.QuestionRequest;
import com.revature.lms.assessment.dto.AssessmentDtos.SubmitAttemptRequest;
import com.revature.lms.assessment.repository.AssessmentRepository;
import com.revature.lms.assessment.repository.AttemptAnswerRepository;
import com.revature.lms.assessment.repository.AttemptRepository;
import com.revature.lms.assessment.repository.QuestionOptionRepository;
import com.revature.lms.assessment.repository.QuestionRepository;
import com.revature.lms.common.exception.M4Exception;
import com.revature.lms.course.domain.Course;
import com.revature.lms.course.repository.CourseRepository;
import com.revature.lms.enrolment.domain.Enrolment;
import com.revature.lms.enrolment.repository.EnrolmentRepository;
import com.revature.lms.identity.domain.enums.RoleName;
import com.revature.lms.identity.security.LmsUserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssessmentServiceTest {

    @Mock private AssessmentRepository assessments;
    @Mock private QuestionRepository questions;
    @Mock private QuestionOptionRepository options;
    @Mock private AttemptRepository attempts;
    @Mock private AttemptAnswerRepository answers;
    @Mock private EnrolmentRepository enrolments;
    @Mock private CourseRepository courses;
    @Mock private ApplicationEventPublisher events;

    private AssessmentService service;
    private Assessment assessment;
    private Course course;
    private LmsUserPrincipal learner;

    @BeforeEach
    void setUp() {
        service = new AssessmentService(assessments, questions, options, attempts, answers,
                enrolments, courses, events);
        assessment = new Assessment(7L, "Quiz", null, 60, null, null, 11L);
        assessment.setStatus(AssessmentStatus.PUBLISHED);
        course = new Course(7L, 11L, "Course", "Description", null, null);
        learner = new LmsUserPrincipal(22L, "learner@example.test", RoleName.LEARNER);

        lenient().when(assessments.findForUpdateById(3L)).thenReturn(Optional.of(assessment));
        lenient().when(courses.findById(7L)).thenReturn(Optional.of(course));
        lenient().when(enrolments.findByUserIdAndCourseId(22L, 7L))
                .thenReturn(Optional.of(new Enrolment(22L, 7L, 22L)));
    }

    @Test
    void submittingWithUnansweredQuestionsScoresThemAsZero() {
        Question answeredQuestion = question(31L, 2L);
        Question unansweredQuestion = question(32L, 3L);
        QuestionOption correctOption = mock(QuestionOption.class);
        when(correctOption.getId()).thenReturn(41L);
        when(correctOption.getQuestionId()).thenReturn(31L);
        when(correctOption.isCorrect()).thenReturn(true);
        when(options.findById(41L)).thenReturn(Optional.of(correctOption));
        when(questions.findByAssessmentIdOrderByPositionAsc(3L))
                .thenReturn(List.of(answeredQuestion, unansweredQuestion));
        when(attempts.countByAssessmentIdAndUserId(3L, 22L)).thenReturn(0L);
        when(attempts.findTopByAssessmentIdAndUserIdOrderByAttemptNumberDesc(3L, 22L))
                .thenReturn(Optional.empty());

        Attempt saved = mock(Attempt.class);
        when(saved.getId()).thenReturn(51L);
        when(saved.getAssessmentId()).thenReturn(3L);
        when(saved.getAttemptNumber()).thenReturn(1);
        when(saved.getScore()).thenReturn(2L);
        when(saved.getMaxScore()).thenReturn(5L);
        when(saved.getScorePercent()).thenReturn(java.math.BigDecimal.valueOf(40));
        when(saved.isPassed()).thenReturn(false);
        when(attempts.saveAndFlush(any(Attempt.class))).thenReturn(saved);

        AttemptResultResponse result = service.submit(3L,
                new SubmitAttemptRequest(List.of(new AnswerRequest(31L, 41L))), learner);

        assertEquals(2, result.questionResults().size());
        assertEquals(2, result.score());
        assertEquals(5, result.maxScore());
        assertEquals(40.0, result.scorePercent());
        assertTrue(result.questionResults().get(0).correct());
        assertNull(result.questionResults().get(1).selectedOptionId());
        assertFalse(result.questionResults().get(1).correct());
        assertEquals(0, result.questionResults().get(1).pointsAwarded());
    }

    @Test
    void learnerWithACompletedEnrolmentCanStillSubmit() {
        // A course with no required lessons marks the enrolment COMPLETED as soon as the learner enrols.
        Enrolment completed = new Enrolment(22L, 7L, 22L);
        completed.setStatus(com.revature.lms.enrolment.domain.EnrolmentStatus.COMPLETED);
        when(enrolments.findByUserIdAndCourseId(22L, 7L)).thenReturn(Optional.of(completed));

        Question onlyQuestion = question(31L, 1L);
        QuestionOption correctOption = mock(QuestionOption.class);
        when(correctOption.getId()).thenReturn(41L);
        when(correctOption.getQuestionId()).thenReturn(31L);
        when(correctOption.isCorrect()).thenReturn(true);
        when(options.findById(41L)).thenReturn(Optional.of(correctOption));
        when(questions.findByAssessmentIdOrderByPositionAsc(3L)).thenReturn(List.of(onlyQuestion));
        when(attempts.countByAssessmentIdAndUserId(3L, 22L)).thenReturn(0L);
        when(attempts.findTopByAssessmentIdAndUserIdOrderByAttemptNumberDesc(3L, 22L))
                .thenReturn(Optional.empty());

        Attempt saved = mock(Attempt.class);
        when(saved.getId()).thenReturn(52L);
        when(saved.getAssessmentId()).thenReturn(3L);
        when(saved.getAttemptNumber()).thenReturn(1);
        when(saved.getScore()).thenReturn(1L);
        when(saved.getMaxScore()).thenReturn(1L);
        when(saved.getScorePercent()).thenReturn(java.math.BigDecimal.valueOf(100));
        when(saved.isPassed()).thenReturn(true);
        when(attempts.saveAndFlush(any(Attempt.class))).thenReturn(saved);

        AttemptResultResponse result = service.submit(3L,
                new SubmitAttemptRequest(List.of(new AnswerRequest(31L, 41L))), learner);

        assertTrue(result.passed());
    }

    @Test
    void cancelledEnrolmentCannotSubmit() {
        Enrolment cancelled = new Enrolment(22L, 7L, 22L);
        cancelled.setStatus(com.revature.lms.enrolment.domain.EnrolmentStatus.CANCELLED);
        when(enrolments.findByUserIdAndCourseId(22L, 7L)).thenReturn(Optional.of(cancelled));

        M4Exception exception = assertThrows(M4Exception.class,
                () -> service.submit(3L, new SubmitAttemptRequest(List.of()), learner));

        assertEquals("NOT_ENROLLED", exception.getCode());
    }

    @Test
    void cannotSubmitAnAssessmentWithoutQuestions() {
        when(questions.findByAssessmentIdOrderByPositionAsc(3L)).thenReturn(List.of());

        M4Exception exception = assertThrows(M4Exception.class,
                () -> service.submit(3L, new SubmitAttemptRequest(List.of()), learner));

        assertEquals("ASSESSMENT_EMPTY", exception.getCode());
        verify(attempts, never()).saveAndFlush(any(Attempt.class));
    }

    @Test
    void courseOwnerCanCreateAnAssessmentWithOrderedQuestionsAndOptions() {
        Assessment savedAssessment = mock(Assessment.class);
        when(savedAssessment.getId()).thenReturn(12L);
        when(savedAssessment.getCourseId()).thenReturn(7L);
        when(savedAssessment.getTitle()).thenReturn("Quiz");
        when(savedAssessment.getPassMarkPercent()).thenReturn(60L);
        when(savedAssessment.getStatus()).thenReturn(AssessmentStatus.DRAFT);
        when(assessments.saveAndFlush(any(Assessment.class))).thenReturn(savedAssessment);

        Question savedQuestion = question(31L, 2L);
        when(savedQuestion.getText()).thenReturn("Question");
        when(savedQuestion.getType()).thenReturn(QuestionType.SINGLE_CHOICE);
        when(savedQuestion.getPosition()).thenReturn(1L);
        when(questions.saveAndFlush(any(Question.class))).thenReturn(savedQuestion);
        when(questions.findByAssessmentIdOrderByPositionAsc(12L)).thenReturn(List.of(savedQuestion));

        QuestionOption savedOption = mock(QuestionOption.class);
        when(savedOption.getId()).thenReturn(41L);
        when(savedOption.getText()).thenReturn("Correct");
        when(savedOption.getPosition()).thenReturn(1L);
        when(savedOption.isCorrect()).thenReturn(true);
        when(options.saveAllAndFlush(any())).thenReturn(List.of(savedOption));
        when(options.findByQuestionIdOrderByPositionAsc(31L)).thenReturn(List.of(savedOption));

        CreateAssessmentRequest request = new CreateAssessmentRequest(" Quiz ", " ", 60, null, null,
                List.of(new QuestionRequest(" Question ", QuestionType.SINGLE_CHOICE, 2,
                        List.of(new OptionRequest(" Correct ", true), new OptionRequest(" Incorrect ", false)))));

        AssessmentResponse result = service.create(7L, request,
                new LmsUserPrincipal(11L, "trainer@example.test", RoleName.TRAINER));

        assertEquals(12L, result.id());
        assertEquals("Quiz", result.title());
        assertNull(result.description());
        assertEquals("Question", result.questions().get(0).text());
        assertTrue(result.questions().get(0).options().get(0).correct());
    }

    @Test
    void cannotCreateAssessmentForAnotherTrainersCourse() {
        CreateAssessmentRequest request = new CreateAssessmentRequest("Quiz", null, 60, null, null,
                List.of(new QuestionRequest("Question", QuestionType.SINGLE_CHOICE, 1,
                        List.of(new OptionRequest("Yes", true), new OptionRequest("No", false)))));

        M4Exception exception = assertThrows(M4Exception.class,
                () -> service.create(7L, request,
                        new LmsUserPrincipal(99L, "other@example.test", RoleName.TRAINER)));

        assertEquals("NOT_COURSE_OWNER", exception.getCode());
        verify(assessments, never()).saveAndFlush(any(Assessment.class));
    }

    @Test
    void rejectsQuestionsThatDoNotHaveExactlyOneCorrectOption() {
        CreateAssessmentRequest request = new CreateAssessmentRequest("Quiz", null, 60, null, null,
                List.of(new QuestionRequest("Question", QuestionType.SINGLE_CHOICE, 1,
                        List.of(new OptionRequest("Yes", true), new OptionRequest("Also yes", true)))));

        M4Exception exception = assertThrows(M4Exception.class,
                () -> service.create(7L, request,
                        new LmsUserPrincipal(11L, "trainer@example.test", RoleName.TRAINER)));

        assertEquals("INVALID_QUESTION", exception.getCode());
    }

    @Test
    void rejectsSingleChoiceQuestionsWithOnlyOneOption() {
        CreateAssessmentRequest request = new CreateAssessmentRequest("Quiz", null, 60, null, null,
                List.of(new QuestionRequest("Question", QuestionType.SINGLE_CHOICE, 1,
                        List.of(new OptionRequest("Yes", true)))));

        M4Exception exception = assertThrows(M4Exception.class,
                () -> service.create(7L, request,
                        new LmsUserPrincipal(11L, "trainer@example.test", RoleName.TRAINER)));

        assertEquals("INVALID_QUESTION", exception.getCode());
    }

    @Test
    void rejectsTrueFalseQuestionsWithMoreThanTwoOptions() {
        CreateAssessmentRequest request = new CreateAssessmentRequest("Quiz", null, 60, null, null,
                List.of(new QuestionRequest("Question", QuestionType.TRUE_FALSE, 1,
                        List.of(new OptionRequest("True", true), new OptionRequest("False", false),
                                new OptionRequest("Maybe", false)))));

        M4Exception exception = assertThrows(M4Exception.class,
                () -> service.create(7L, request,
                        new LmsUserPrincipal(11L, "trainer@example.test", RoleName.TRAINER)));

        assertEquals("INVALID_QUESTION", exception.getCode());
    }

    @Test
    void publishesDraftAssessmentWithQuestions() {
        assessment.setStatus(AssessmentStatus.DRAFT);
        Question item = new Question(3L, "Question", QuestionType.SINGLE_CHOICE, 2, 1L, 11L);
        when(questions.findByAssessmentIdOrderByPositionAsc(3L)).thenReturn(List.of(item));
        when(questions.findByAssessmentIdOrderByPositionAsc(null)).thenReturn(List.of());

        AssessmentResponse result = service.publish(3L,
                new LmsUserPrincipal(11L, "trainer@example.test", RoleName.TRAINER));

        assertEquals(AssessmentStatus.PUBLISHED, result.status());
        verify(assessments).findForUpdateById(3L);
    }

    @Test
    void learnerSeesOnlyPublishedAssessmentsForAnEnrolledCourse() {
        Assessment draft = new Assessment(7L, "Draft", null, 60, null, null, 11L);
        Assessment published = new Assessment(7L, "Published", null, 60, null, null, 11L);
        published.setStatus(AssessmentStatus.PUBLISHED);
        when(assessments.findByCourseIdOrderByIdAsc(7L)).thenReturn(List.of(draft, published));
        when(questions.findByAssessmentIdOrderByPositionAsc(null)).thenReturn(List.of());

        List<AssessmentSummaryResponse> result = service.listForCourse(7L, learner);

        assertEquals(1, result.size());
        assertEquals("Published", result.get(0).title());
    }

    @Test
    void learnerAssessmentResponseDoesNotRevealCorrectOptions() {
        Question item = question(31L, 2L);
        when(item.getText()).thenReturn("Question");
        when(item.getType()).thenReturn(QuestionType.SINGLE_CHOICE);
        when(item.getPosition()).thenReturn(1L);
        QuestionOption option = mock(QuestionOption.class);
        when(option.getId()).thenReturn(41L);
        when(option.getText()).thenReturn("Correct");
        when(option.getPosition()).thenReturn(1L);
        when(assessments.findById(3L)).thenReturn(Optional.of(assessment));
        when(questions.findByAssessmentIdOrderByPositionAsc(null)).thenReturn(List.of(item));
        when(options.findByQuestionIdOrderByPositionAsc(31L)).thenReturn(List.of(option));

        AssessmentResponse result = service.getAssessment(3L, learner);

        assertNull(result.questions().get(0).options().get(0).correct());
    }

    @Test
    void rejectsDuplicateQuestionAnswers() {
        Question item = question(31L, 2L);
        when(questions.findByAssessmentIdOrderByPositionAsc(3L)).thenReturn(List.of(item));

        M4Exception exception = assertThrows(M4Exception.class, () -> service.submit(3L,
                new SubmitAttemptRequest(List.of(new AnswerRequest(31L, 41L), new AnswerRequest(31L, 41L))),
                learner));

        assertEquals("INVALID_ANSWER", exception.getCode());
        verify(attempts, never()).saveAndFlush(any(Attempt.class));
    }

    @Test
    void preventsSubmittingAfterMaxAttemptsAreUsed() {
        Assessment oneAttemptAssessment = new Assessment(7L, "Quiz", null, 60, null, 1, 11L);
        oneAttemptAssessment.setStatus(AssessmentStatus.PUBLISHED);
        when(assessments.findForUpdateById(3L)).thenReturn(Optional.of(oneAttemptAssessment));
        Question item = question(31L, 2L);
        when(questions.findByAssessmentIdOrderByPositionAsc(3L)).thenReturn(List.of(item));
        when(attempts.countByAssessmentIdAndUserId(3L, 22L)).thenReturn(1L);

        M4Exception exception = assertThrows(M4Exception.class, () -> service.submit(3L,
                new SubmitAttemptRequest(List.of()), learner));

        assertEquals("MAX_ATTEMPTS_REACHED", exception.getCode());
        verify(attempts, never()).saveAndFlush(any(Attempt.class));
    }

    @Test
    void learnerCanReadTheirOwnAttempts() {
        Attempt attempt = mock(Attempt.class);
        when(attempt.getId()).thenReturn(51L);
        when(attempt.getAssessmentId()).thenReturn(3L);
        when(attempt.getAttemptNumber()).thenReturn(1);
        when(attempt.getScore()).thenReturn(2L);
        when(attempt.getMaxScore()).thenReturn(2L);
        when(attempt.getScorePercent()).thenReturn(java.math.BigDecimal.valueOf(100));
        when(attempt.isPassed()).thenReturn(true);
        when(assessments.findById(3L)).thenReturn(Optional.of(assessment));
        when(attempts.findByAssessmentIdAndUserIdOrderBySubmittedAtDescIdDesc(3L, 22L))
                .thenReturn(List.of(attempt));
        when(answers.findByAttemptIdOrderByIdAsc(51L)).thenReturn(List.of());

        List<AttemptResultResponse> result = service.myAttempts(3L, learner);

        assertEquals(1, result.size());
        assertEquals(51L, result.get(0).attemptId());
        assertTrue(result.get(0).passed());
    }

    @Test
    void learnerCannotReadAnotherLearnersAttempt() {
        Attempt attempt = mock(Attempt.class);
        when(attempt.getUserId()).thenReturn(99L);
        when(attempts.findById(51L)).thenReturn(Optional.of(attempt));

        M4Exception exception = assertThrows(M4Exception.class, () -> service.getAttempt(51L, learner));

        assertEquals("NOT_ATTEMPT_OWNER", exception.getCode());
    }

    private Question question(long id, long points) {
        Question question = mock(Question.class);
        when(question.getId()).thenReturn(id);
        lenient().when(question.getPoints()).thenReturn(points);
        return question;
    }
}
