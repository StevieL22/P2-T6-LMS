package com.revature.lms.assessment.application.service;

import com.revature.lms.assessment.AssessmentFixtures;
import com.revature.lms.assessment.application.dto.AssessmentResponse;
import com.revature.lms.assessment.application.dto.AssessmentResponse.QuestionView;
import com.revature.lms.assessment.application.dto.AssessmentResponse.TestCaseView;
import com.revature.lms.assessment.application.dto.AttemptResultResponse;
import com.revature.lms.assessment.application.dto.AttemptResultResponse.AnswerResult;
import com.revature.lms.assessment.application.dto.CreateAssessmentRequest;
import com.revature.lms.assessment.application.dto.OptionRequest;
import com.revature.lms.assessment.application.dto.QuestionRequest;
import com.revature.lms.assessment.application.dto.RunCodeRequest;
import com.revature.lms.assessment.application.dto.RunSamplesResponse;
import com.revature.lms.assessment.application.dto.SubmitAttemptRequest;
import com.revature.lms.assessment.application.dto.SubmitAttemptRequest.Answer;
import com.revature.lms.assessment.application.dto.TestCaseRequest;
import com.revature.lms.assessment.application.mapper.AssessmentMapper;
import com.revature.lms.assessment.application.mapper.AttemptMapper;
import com.revature.lms.assessment.application.service.CourseGateway.CourseSummary;
import com.revature.lms.assessment.coding.CaseOutput;
import com.revature.lms.assessment.coding.CodeRunResult;
import com.revature.lms.assessment.coding.CodeRunner;
import com.revature.lms.assessment.coding.RunOutcome;
import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.entity.Attempt;
import com.revature.lms.assessment.domain.entity.AttemptAnswer;
import com.revature.lms.assessment.domain.entity.Question;
import com.revature.lms.assessment.domain.entity.QuestionTestCase;
import com.revature.lms.assessment.domain.enums.AssessmentStatus;
import com.revature.lms.assessment.domain.enums.AttemptStatus;
import com.revature.lms.assessment.domain.enums.CodeLanguage;
import com.revature.lms.assessment.domain.enums.QuestionType;
import com.revature.lms.assessment.domain.enums.UserRole;
import com.revature.lms.assessment.exception.AssessmentAccessDeniedException;
import com.revature.lms.assessment.exception.AttemptExpiredException;
import com.revature.lms.assessment.exception.AttemptNotInProgressException;
import com.revature.lms.assessment.exception.InvalidAnswerException;
import com.revature.lms.assessment.exception.InvalidQuestionException;
import com.revature.lms.assessment.repository.AssessmentRepository;
import com.revature.lms.assessment.repository.AttemptRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * CODING questions end to end through the services (with a fake code runner):
 * the trainer creates one with test cases, the learner sees only the SAMPLE tests, runs them,
 * and on submit the server runs ALL tests: points = question points * passed / total (rounded down).
 *
 * The quiz = the usual fixture quiz (Q1 id 10: 2 points, Q2 id 11: 1 point) + Q3 id 12, a 9-point
 * CODING question "greet the name" with test cases Ada (sample), Linus (hidden), Grace (hidden). Total 12.
 */
@ExtendWith(MockitoExtension.class)
class CodingQuestionsTest {

    private static final Long COURSE_ID = 100L;
    private static final Long QUIZ_ID = 50L;
    private static final Long ATTEMPT_ID = 900L;
    private static final Long CODING_QUESTION_ID = 12L;

    private static final Instant NOW_INSTANT = Instant.parse("2026-12-03T10:00:00Z");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(NOW_INSTANT, ZoneOffset.UTC);
    private static final Clock CLOCK = Clock.fixed(NOW_INSTANT, ZoneOffset.UTC);

    private static final CurrentUser OWNER = new CurrentUser(5L, UserRole.TRAINER);
    private static final CurrentUser LEARNER = new CurrentUser(7L, UserRole.LEARNER);
    private static final CurrentUser OTHER_LEARNER = new CurrentUser(8L, UserRole.LEARNER);

    /**
     * Fake runner: code "GOOD" greets everyone correctly; "SAMPLE_ONLY" only gets the sample (Ada) right
     * (hard-coding the sample - exactly what hidden tests are for); anything else prints "nope".
     */
    private static final CodeRunner FAKE_RUNNER = (language, code, inputs) -> new CodeRunResult(true, null,
            inputs.stream().map(input -> new CaseOutput(RunOutcome.OK,
                    code.equals("GOOD") || (code.equals("SAMPLE_ONLY") && input.equals("Ada")) ? "Hello, " + input : "nope"))
                    .toList());

    @Mock
    private AssessmentRepository assessmentRepository;

    @Mock
    private AttemptRepository attemptRepository;

    @Mock
    private CourseGateway courseGateway;

    @Mock
    private LearnerEnrollmentGateway enrollmentGateway;

    private AssessmentService assessmentService;
    private AttemptService attemptService;
    private Assessment quiz;

    @BeforeEach
    void setUp() {
        AssessmentMapper mapper = new AssessmentMapper(CLOCK);
        assessmentService = new AssessmentService(assessmentRepository, courseGateway, enrollmentGateway, mapper,
                new CodingSettings(true), CLOCK);
        attemptService = new AttemptService(attemptRepository, assessmentRepository, courseGateway, enrollmentGateway,
                mapper, new AttemptMapper(), new CodingGrader(FAKE_RUNNER, new CodingSettings(true)), CLOCK);

        quiz = savedQuizWithCodingQuestion();
        lenient().when(assessmentRepository.findByIdAndActiveTrue(QUIZ_ID)).thenReturn(Optional.of(quiz));
        lenient().when(courseGateway.findCourse(COURSE_ID))
                .thenReturn(Optional.of(new CourseSummary(COURSE_ID, OWNER.userId(), "Java Fundamentals")));
        lenient().when(enrollmentGateway.isActivelyEnrolled(LEARNER.userId(), COURSE_ID)).thenReturn(true);
    }

    // ================================================================== trainer creates

    @Nested
    class Create {

        @Test
        void aCodingQuestionIsSavedWithLanguageStarterCodeAndOrderedTestCases() {
            when(assessmentRepository.save(any(Assessment.class))).thenAnswer(call -> call.getArgument(0));

            AssessmentResponse response = assessmentService.create(COURSE_ID, requestWith(codingRequest()), OWNER);

            ArgumentCaptor<Assessment> saved = ArgumentCaptor.forClass(Assessment.class);
            verify(assessmentRepository).save(saved.capture());
            Question question = saved.getValue().getQuestions().getFirst();
            assertThat(question.getQuestionType()).isEqualTo(QuestionType.CODING);
            assertThat(question.getLanguage()).isEqualTo(CodeLanguage.JAVA);
            assertThat(question.getStarterCode()).isEqualTo(AssessmentFixtures.GREETING_STARTER);
            assertThat(question.getOptions()).isEmpty();
            assertThat(question.getTestCases()).extracting(QuestionTestCase::getInput).containsExactly("Ada", "Linus", "Grace");
            assertThat(question.getTestCases()).extracting(QuestionTestCase::getPosition).containsExactly(1L, 2L, 3L);
            assertThat(question.getTestCases()).extracting(QuestionTestCase::isSample).containsExactly(true, false, false);

            // the trainer sees every test case, hidden ones included
            QuestionView view = response.questions().getFirst();
            assertThat(view.testCases()).extracting(TestCaseView::input).containsExactly("Ada", "Linus", "Grace");
            assertThat(view.testCases()).extracting(TestCaseView::sample).containsExactly(true, false, false);
        }

        @Test
        void aCodingQuestionMayNotHaveOptions() {
            assertInvalid(new QuestionRequest("Greet", QuestionType.CODING, 5L,
                    List.of(new OptionRequest("a", true), new OptionRequest("b", false)), CodeLanguage.JAVA, "",
                    testCases()), "Question 1");
        }

        @Test
        void aCodingQuestionNeedsALanguage() {
            assertInvalid(new QuestionRequest("Greet", QuestionType.CODING, 5L, null, null, "", testCases()), "language");
        }

        @Test
        void aCodingQuestionNeedsTestCasesIncludingASample() {
            assertInvalid(new QuestionRequest("Greet", QuestionType.CODING, 5L, null, CodeLanguage.JAVA, "", List.of()),
                    "test case");
            assertInvalid(new QuestionRequest("Greet", QuestionType.CODING, 5L, null, CodeLanguage.JAVA, "",
                    List.of(new TestCaseRequest("Linus", "Hello, Linus", false))), "sample");
        }

        @Test
        void aChoiceQuestionMayNotHaveTestCasesAndStillNeedsTwoOptions() {
            assertInvalid(new QuestionRequest("Pick", QuestionType.SINGLE_CHOICE, 1L,
                    List.of(new OptionRequest("a", true), new OptionRequest("b", false)), null, null, testCases()),
                    "test cases");
            assertInvalid(new QuestionRequest("Pick", QuestionType.SINGLE_CHOICE, 1L,
                    List.of(new OptionRequest("a", true))), "2 to 6 options");
            assertInvalid(new QuestionRequest("Pick", QuestionType.SINGLE_CHOICE, 1L, null), "2 to 6 options");
        }

        @Test
        void codingQuestionsAreRefusedWhenCodingIsDisabled() {
            AssessmentService disabled = new AssessmentService(assessmentRepository, courseGateway, enrollmentGateway,
                    new AssessmentMapper(CLOCK), new CodingSettings(false), CLOCK);

            assertThatThrownBy(() -> disabled.create(COURSE_ID, requestWith(codingRequest()), OWNER))
                    .isInstanceOf(InvalidQuestionException.class)
                    .hasMessageContaining("not enabled");
        }

        private void assertInvalid(QuestionRequest question, String messagePart) {
            assertThatThrownBy(() -> assessmentService.create(COURSE_ID, requestWith(question), OWNER))
                    .isInstanceOf(InvalidQuestionException.class)
                    .hasFieldOrPropertyWithValue("code", "INVALID_QUESTION")
                    .hasMessageContaining(messagePart);
        }
    }

    // ================================================================== learner view

    @Nested
    class LearnerView {

        @Test
        void learnersSeeTheStarterCodeAndSampleTestsButNeverTheHiddenOnes() {
            AssessmentResponse response = assessmentService.getById(QUIZ_ID, LEARNER);

            QuestionView coding = response.questions().get(2);
            assertThat(coding.type()).isEqualTo(QuestionType.CODING);
            assertThat(coding.language()).isEqualTo(CodeLanguage.JAVA);
            assertThat(coding.starterCode()).isEqualTo(AssessmentFixtures.GREETING_STARTER);
            assertThat(coding.sampleTests()).containsExactly(new TestCaseView("Ada", "Hello, Ada", null));
            assertThat(coding.hiddenTestCount()).isEqualTo(2);
            assertThat(coding.testCases()).isNull();
            assertThat(response.toString()).doesNotContain("Linus", "Grace");
        }

        @Test
        void choiceQuestionsHaveNoCodingFields() {
            QuestionView choice = assessmentService.getById(QUIZ_ID, LEARNER).questions().getFirst();

            assertThat(choice.language()).isNull();
            assertThat(choice.starterCode()).isNull();
            assertThat(choice.sampleTests()).isNull();
            assertThat(choice.hiddenTestCount()).isNull();
            assertThat(choice.testCases()).isNull();
        }
    }

    // ================================================================== submit

    @Nested
    class Submit {

        @Test
        void theServerRunsAllTestsAndAwardsPartialPoints() {
            Attempt attempt = givenOpenAttempt(LEARNER);

            AttemptResultResponse result = attemptService.submit(ATTEMPT_ID, submit(
                    new Answer(10L, 20L), new Answer(11L, 23L), new Answer(CODING_QUESTION_ID, null, "SAMPLE_ONLY")), LEARNER);

            AnswerResult coding = result.answers().get(2);
            assertThat(coding.questionId()).isEqualTo(CODING_QUESTION_ID);
            assertThat(coding.selectedOptionId()).isNull();
            assertThat(coding.code()).isEqualTo("SAMPLE_ONLY");
            assertThat(coding.testsPassed()).isEqualTo(1L);
            assertThat(coding.testsTotal()).isEqualTo(3L);
            assertThat(coding.pointsAwarded()).isEqualTo(3L);          // 9 * 1/3
            assertThat(coding.correct()).isFalse();
            assertThat(result.earnedPoints()).isEqualTo(6L);           // 2 + 1 + 3
            assertThat(result.totalPoints()).isEqualTo(12L);
            assertThat(result.score()).isEqualTo(50L);
            assertThat(result.toString()).doesNotContain("Linus", "Grace");

            AttemptAnswer stored = attempt.getAnswers().get(2);
            assertThat(stored.getCodeAnswer()).isEqualTo("SAMPLE_ONLY");
            assertThat(stored.getSelectedOptionId()).isNull();
            assertThat(stored.getTestsPassed()).isEqualTo(1L);
            assertThat(stored.getTestsTotal()).isEqualTo(3L);
        }

        @Test
        void passingEveryTestGivesFullPointsAndCountsAsCorrect() {
            givenOpenAttempt(LEARNER);

            AttemptResultResponse result = attemptService.submit(ATTEMPT_ID,
                    submit(new Answer(CODING_QUESTION_ID, null, "GOOD")), LEARNER);

            assertThat(result.answers().getFirst().pointsAwarded()).isEqualTo(9L);
            assertThat(result.answers().getFirst().correct()).isTrue();
        }

        @Test
        void choiceAnswersKeepWorkingAndHaveNoCodingFields() {
            givenOpenAttempt(LEARNER);

            AnswerResult choice = attemptService.submit(ATTEMPT_ID, submit(new Answer(10L, 20L)), LEARNER).answers().getFirst();

            assertThat(choice.code()).isNull();
            assertThat(choice.testsPassed()).isNull();
            assertThat(choice.testsTotal()).isNull();
        }

        @Test
        void answersMustMatchTheQuestionType() {
            givenOpenAttempt(LEARNER);

            assertInvalidAnswer(new Answer(10L, null, "GOOD"));              // code for a choice question
            assertInvalidAnswer(new Answer(CODING_QUESTION_ID, 20L, null));  // option for a coding question
            assertInvalidAnswer(new Answer(CODING_QUESTION_ID, null, "  ")); // empty code
            assertInvalidAnswer(new Answer(10L, null, null));                // nothing chosen
        }

        private void assertInvalidAnswer(Answer answer) {
            assertThatThrownBy(() -> attemptService.submit(ATTEMPT_ID, submit(answer), LEARNER))
                    .isInstanceOf(InvalidAnswerException.class);
        }
    }

    // ================================================================== run samples while taking the quiz

    @Nested
    class RunSamples {

        @Test
        void theLearnerRunsTheSampleTestsOfTheirOpenAttempt() {
            givenOpenAttempt(LEARNER);

            RunSamplesResponse response = attemptService.runSamples(ATTEMPT_ID, CODING_QUESTION_ID,
                    new RunCodeRequest("SAMPLE_ONLY"), LEARNER);

            assertThat(response.compiled()).isTrue();
            assertThat(response.results()).singleElement().satisfies(sample -> {
                assertThat(sample.input()).isEqualTo("Ada");
                assertThat(sample.passed()).isTrue();
            });
        }

        @Test
        void onlyTheLearnerWhoOwnsTheAttemptMayRunCode() {
            givenOpenAttempt(LEARNER);

            assertThatThrownBy(() -> attemptService.runSamples(ATTEMPT_ID, CODING_QUESTION_ID,
                    new RunCodeRequest("GOOD"), OTHER_LEARNER))
                    .isInstanceOf(AssessmentAccessDeniedException.class)
                    .hasFieldOrPropertyWithValue("code", "NOT_ATTEMPT_OWNER");
            assertThatThrownBy(() -> attemptService.runSamples(ATTEMPT_ID, CODING_QUESTION_ID,
                    new RunCodeRequest("GOOD"), OWNER))
                    .isInstanceOf(AssessmentAccessDeniedException.class);
        }

        @Test
        void aSubmittedAttemptCannotRunCode() {
            Attempt attempt = givenOpenAttempt(LEARNER);
            attempt.setStatus(AttemptStatus.SUBMITTED);

            assertThatThrownBy(() -> attemptService.runSamples(ATTEMPT_ID, CODING_QUESTION_ID,
                    new RunCodeRequest("GOOD"), LEARNER)).isInstanceOf(AttemptNotInProgressException.class);
        }

        @Test
        void afterTheDeadlinePlusGraceTheAttemptExpires() {
            Attempt attempt = givenOpenAttempt(LEARNER);
            attempt.setDeadlineAt(NOW.minusMinutes(1));

            assertThatThrownBy(() -> attemptService.runSamples(ATTEMPT_ID, CODING_QUESTION_ID,
                    new RunCodeRequest("GOOD"), LEARNER)).isInstanceOf(AttemptExpiredException.class);
            assertThat(attempt.getStatus()).isEqualTo(AttemptStatus.EXPIRED);
        }

        @Test
        void theQuestionMustBeACodingQuestionOfThisQuiz() {
            givenOpenAttempt(LEARNER);

            assertThatThrownBy(() -> attemptService.runSamples(ATTEMPT_ID, 999L, new RunCodeRequest("GOOD"), LEARNER))
                    .isInstanceOf(InvalidAnswerException.class);
            assertThatThrownBy(() -> attemptService.runSamples(ATTEMPT_ID, 10L, new RunCodeRequest("GOOD"), LEARNER))
                    .isInstanceOf(InvalidAnswerException.class)
                    .hasMessageContaining("not a coding question");
        }
    }

    // ================================================================== helpers

    private Attempt givenOpenAttempt(CurrentUser learner) {
        Attempt attempt = AssessmentFixtures.inProgressAttempt(quiz, learner.userId(), 1, NOW.minusMinutes(5), null);
        attempt.setId(ATTEMPT_ID);
        when(attemptRepository.findById(ATTEMPT_ID)).thenReturn(Optional.of(attempt));
        return attempt;
    }

    private static SubmitAttemptRequest submit(Answer... answers) {
        return new SubmitAttemptRequest(new ArrayList<>(List.of(answers)));
    }

    private static List<TestCaseRequest> testCases() {
        return List.of(new TestCaseRequest("Ada", "Hello, Ada", true),
                new TestCaseRequest("Linus", "Hello, Linus", false),
                new TestCaseRequest("Grace", "Hello, Grace", false));
    }

    private static QuestionRequest codingRequest() {
        return new QuestionRequest("Read a name and greet it.", QuestionType.CODING, 9L, null, CodeLanguage.JAVA,
                AssessmentFixtures.GREETING_STARTER, testCases());
    }

    private static CreateAssessmentRequest requestWith(QuestionRequest... questions) {
        return new CreateAssessmentRequest("Coding Quiz", null, 70L, 3L, null, null, List.of(questions));
    }

    /** The fixture quiz + the coding question, with ids as if loaded from the database. */
    private static Assessment savedQuizWithCodingQuestion() {
        Assessment quiz = AssessmentFixtures.javaQuiz(COURSE_ID, OWNER.userId());
        quiz.addQuestion(AssessmentFixtures.codingQuestion(9L));
        quiz.setId(QUIZ_ID);
        quiz.setStatus(AssessmentStatus.PUBLISHED);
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
