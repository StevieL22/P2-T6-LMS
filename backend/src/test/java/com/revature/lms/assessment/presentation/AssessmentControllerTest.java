package com.revature.lms.assessment.presentation;

import com.revature.lms.assessment.application.dto.AssessmentResponse;
import com.revature.lms.assessment.application.dto.AssessmentResponse.OptionView;
import com.revature.lms.assessment.application.dto.AssessmentResponse.QuestionView;
import com.revature.lms.assessment.application.dto.AssessmentSummaryResponse;
import com.revature.lms.assessment.application.dto.CreateAssessmentRequest;
import com.revature.lms.assessment.application.dto.UpdateSettingsRequest;
import com.revature.lms.assessment.application.service.AssessmentService;
import com.revature.lms.assessment.application.service.CurrentUser;
import com.revature.lms.assessment.config.AssessmentSecurityConfig;
import com.revature.lms.assessment.domain.enums.AssessmentStatus;
import com.revature.lms.assessment.domain.enums.QuestionType;
import com.revature.lms.assessment.domain.enums.UserRole;
import com.revature.lms.assessment.exception.AssessmentAccessDeniedException;
import com.revature.lms.assessment.exception.AssessmentNotEditableException;
import com.revature.lms.assessment.exception.AssessmentNotFoundException;
import com.revature.lms.assessment.exception.InvalidQuestionException;
import com.revature.lms.assessment.security.JwtCurrentUserProvider;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;

import static com.revature.lms.assessment.presentation.WebTestSupport.asUser;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc tests for AssessmentController: the HTTP side only (URLs, status codes, JSON, validation,
 * who may call what). The service is a mock - its rules are already covered by AssessmentServiceTest.
 * Error bodies always have: timestamp, status, code, message, path, fieldErrors, traceId.
 */
@WebMvcTest(controllers = AssessmentController.class)
@Import({AssessmentSecurityConfig.class, JwtCurrentUserProvider.class})
@TestPropertySource(properties = {WebTestSupport.SECRET_PROPERTY, WebTestSupport.ISSUER_PROPERTY})
@ActiveProfiles("test")
class AssessmentControllerTest {

    private static final long COURSE_ID = 100L;
    private static final long QUIZ_ID = 50L;
    private static final CurrentUser OWNER = new CurrentUser(5L, UserRole.TRAINER);
    private static final CurrentUser LEARNER = new CurrentUser(7L, UserRole.LEARNER);
    private static final CurrentUser ADMIN = new CurrentUser(1L, UserRole.ADMIN);

    private static final String VALID_BODY = """
            {
              "title": "Java Basics Quiz",
              "description": "Week 1",
              "passingScore": 70,
              "maxAttempts": 3,
              "timeLimitMinutes": 15,
              "questions": [
                {
                  "prompt": "Which type holds whole numbers?",
                  "type": "SINGLE_CHOICE",
                  "points": 2,
                  "options": [ { "text": "int", "correct": true }, { "text": "String", "correct": false } ]
                }
              ]
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AssessmentService assessmentService;

    // ================================================================== create

    @Nested
    class Create {

        @Test
        void trainerCreatesAQuizAndGets201WithItsLocation() throws Exception {
            when(assessmentService.create(eq(COURSE_ID), any(CreateAssessmentRequest.class), eq(OWNER)))
                    .thenReturn(quiz(AssessmentStatus.DRAFT, true));

            mockMvc.perform(post("/api/v1/courses/{courseId}/assessments", COURSE_ID).with(as(OWNER))
                            .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location", "http://localhost/api/v1/assessments/" + QUIZ_ID))
                    .andExpect(jsonPath("$.id").value(QUIZ_ID))
                    .andExpect(jsonPath("$.status").value("DRAFT"))
                    .andExpect(jsonPath("$.questions[0].options[0].correct").value(true));  // trainers see answers
        }

        @Test
        void theLoggedInUserFromTheTokenIsPassedToTheService() throws Exception {
            when(assessmentService.create(eq(COURSE_ID), any(), any())).thenReturn(quiz(AssessmentStatus.DRAFT, true));

            mockMvc.perform(post("/api/v1/courses/{courseId}/assessments", COURSE_ID).with(as(ADMIN))
                    .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY));

            verify(assessmentService).create(eq(COURSE_ID), any(), eq(ADMIN));
        }

        @Test
        void blankTitleAndMissingQuestionsAre400WithFieldErrors() throws Exception {
            String body = """
                    { "title": " ", "passingScore": 70, "maxAttempts": 3, "questions": [] }
                    """;

            mockMvc.perform(post("/api/v1/courses/{courseId}/assessments", COURSE_ID).with(as(OWNER))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.path").value("/api/v1/courses/100/assessments"))
                    .andExpect(jsonPath("$.fieldErrors[?(@.field == 'title')]").exists())
                    .andExpect(jsonPath("$.fieldErrors[?(@.field == 'questions')]").exists())
                    .andExpect(jsonPath("$.timestamp").exists())
                    .andExpect(jsonPath("$.traceId").isNotEmpty());
            verifyNoInteractions(assessmentService);
        }

        @Test
        void passingScoreAbove100IsRejected() throws Exception {
            mockMvc.perform(post("/api/v1/courses/{courseId}/assessments", COURSE_ID).with(as(OWNER))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_BODY.replace("\"passingScore\": 70", "\"passingScore\": 101")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("passingScore"));
        }

        @Test
        void brokenJsonIs400MalformedRequest() throws Exception {
            mockMvc.perform(post("/api/v1/courses/{courseId}/assessments", COURSE_ID).with(as(OWNER))
                            .contentType(MediaType.APPLICATION_JSON).content("{ \"title\": "))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        }

        @Test
        void ruleBrokenInTheServiceComesBackAs400WithItsCode() throws Exception {
            when(assessmentService.create(eq(COURSE_ID), any(), eq(OWNER)))
                    .thenThrow(new InvalidQuestionException("Question 1 must have exactly one correct option (found 2)."));

            mockMvc.perform(post("/api/v1/courses/{courseId}/assessments", COURSE_ID).with(as(OWNER))
                            .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_QUESTION"))
                    .andExpect(jsonPath("$.message").value("Question 1 must have exactly one correct option (found 2)."));
        }

        @Test
        void trainerOfAnotherCourseGets403FromTheOwnershipCheck() throws Exception {
            when(assessmentService.create(eq(COURSE_ID), any(), any()))
                    .thenThrow(AssessmentAccessDeniedException.notCourseOwner());

            mockMvc.perform(post("/api/v1/courses/{courseId}/assessments", COURSE_ID).with(asUser(6, UserRole.TRAINER))
                            .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("NOT_COURSE_OWNER"));
        }

        @Test
        void learnersCannotEvenReachTheCreateEndpoint() throws Exception {
            mockMvc.perform(post("/api/v1/courses/{courseId}/assessments", COURSE_ID).with(as(LEARNER))
                            .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
            verifyNoInteractions(assessmentService);
        }

        @Test
        void withoutATokenItIs401() throws Exception {
            mockMvc.perform(post("/api/v1/courses/{courseId}/assessments", COURSE_ID)
                            .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
            verifyNoInteractions(assessmentService);
        }
    }

    // ================================================================== read

    @Nested
    class Read {

        @Test
        void listOfACoursesQuizzes() throws Exception {
            when(assessmentService.listForCourse(COURSE_ID, LEARNER)).thenReturn(List.of(summary()));

            mockMvc.perform(get("/api/v1/courses/{courseId}/assessments", COURSE_ID).with(as(LEARNER)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].id").value(QUIZ_ID))
                    .andExpect(jsonPath("$[0].questionCount").value(1))
                    .andExpect(jsonPath("$[0].acceptingAttempts").value(true));
        }

        @Test
        void learnerViewOfAQuizHasNoCorrectFieldAtAll() throws Exception {
            when(assessmentService.getById(QUIZ_ID, LEARNER)).thenReturn(quiz(AssessmentStatus.PUBLISHED, false));

            mockMvc.perform(get("/api/v1/assessments/{assessmentId}", QUIZ_ID).with(as(LEARNER)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.questions[0].options[0].text").value("int"))
                    // Not even "correct": null - the key is left out, so nothing hints at the answer.
                    .andExpect(content().string(not(containsString("\"correct\""))));
        }

        @Test
        void unknownQuizIs404WithTheErrorFormat() throws Exception {
            when(assessmentService.getById(404L, OWNER)).thenThrow(new AssessmentNotFoundException(404L));

            mockMvc.perform(get("/api/v1/assessments/{assessmentId}", 404L).with(as(OWNER)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.code").value("ASSESSMENT_NOT_FOUND"))
                    .andExpect(jsonPath("$.path").value("/api/v1/assessments/404"));
        }

        @Test
        void idThatIsNotANumberIs400() throws Exception {
            mockMvc.perform(get("/api/v1/assessments/{assessmentId}", "abc").with(as(OWNER)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
            verifyNoInteractions(assessmentService);
        }

        @Test
        void traceIdFromTheCallerIsEchoedSoLogsCanBeMatched() throws Exception {
            when(assessmentService.getById(404L, OWNER)).thenThrow(new AssessmentNotFoundException(404L));

            mockMvc.perform(get("/api/v1/assessments/{assessmentId}", 404L).with(as(OWNER)).header("X-Trace-Id", "abc-123"))
                    .andExpect(jsonPath("$.traceId").value("abc-123"));
        }

        @Test
        void unexpectedErrorsAre500WithoutLeakingDetails() throws Exception {
            when(assessmentService.getById(QUIZ_ID, OWNER)).thenThrow(new IllegalStateException("SQL: select * from secret_table"));

            mockMvc.perform(get("/api/v1/assessments/{assessmentId}", QUIZ_ID).with(as(OWNER)))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                    .andExpect(content().string(not(containsString("secret_table"))));
        }
    }

    // ================================================================== change

    @Nested
    class Change {

        @Test
        void editADraftWithPut() throws Exception {
            when(assessmentService.updateDraft(eq(QUIZ_ID), any(CreateAssessmentRequest.class), eq(OWNER)))
                    .thenReturn(quiz(AssessmentStatus.DRAFT, true));

            mockMvc.perform(put("/api/v1/assessments/{assessmentId}", QUIZ_ID).with(as(OWNER))
                            .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title").value("Java Basics Quiz"));
        }

        @Test
        void editingAPublishedQuizIs409() throws Exception {
            when(assessmentService.updateDraft(eq(QUIZ_ID), any(), eq(OWNER)))
                    .thenThrow(new AssessmentNotEditableException("Only DRAFT assessments can be edited."));

            mockMvc.perform(put("/api/v1/assessments/{assessmentId}", QUIZ_ID).with(as(OWNER))
                            .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("ASSESSMENT_NOT_EDITABLE"));
        }

        @Test
        void changeSettings() throws Exception {
            when(assessmentService.updateSettings(eq(QUIZ_ID), any(UpdateSettingsRequest.class), eq(OWNER)))
                    .thenReturn(quiz(AssessmentStatus.PUBLISHED, true));

            mockMvc.perform(patch("/api/v1/assessments/{assessmentId}/settings", QUIZ_ID).with(as(OWNER))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{ \"maxAttempts\": 5, \"timeLimitMinutes\": null, \"dueAt\": null }"))
                    .andExpect(status().isOk());
        }

        @Test
        void settingsNeedMaxAttempts() throws Exception {
            mockMvc.perform(patch("/api/v1/assessments/{assessmentId}/settings", QUIZ_ID).with(as(OWNER))
                            .contentType(MediaType.APPLICATION_JSON).content("{ \"timeLimitMinutes\": 10 }"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("maxAttempts"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"publish", "close", "reopen", "archive"})
        void lifecycleActionsArePatchesWithNoBody(String action) throws Exception {
            AssessmentResponse response = quiz(AssessmentStatus.PUBLISHED, true);
            when(assessmentService.publish(QUIZ_ID, OWNER)).thenReturn(response);
            when(assessmentService.close(QUIZ_ID, OWNER)).thenReturn(response);
            when(assessmentService.reopen(QUIZ_ID, OWNER)).thenReturn(response);
            when(assessmentService.archive(QUIZ_ID, OWNER)).thenReturn(response);

            mockMvc.perform(patch("/api/v1/assessments/{assessmentId}/" + action, QUIZ_ID).with(as(OWNER)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(QUIZ_ID));
        }

        @Test
        void softDeleteIs204() throws Exception {
            mockMvc.perform(delete("/api/v1/assessments/{assessmentId}", QUIZ_ID).with(as(OWNER)))
                    .andExpect(status().isNoContent());

            verify(assessmentService).delete(QUIZ_ID, OWNER);
        }

        @ParameterizedTest
        @ValueSource(strings = {"publish", "close", "reopen", "archive", "settings"})
        void learnersCannotManageQuizzes(String action) throws Exception {
            mockMvc.perform(patch("/api/v1/assessments/{assessmentId}/" + action, QUIZ_ID).with(as(LEARNER))
                            .contentType(MediaType.APPLICATION_JSON).content("{ \"maxAttempts\": 5 }"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
            verifyNoInteractions(assessmentService);
        }

        @Test
        void learnersCannotEditOrDelete() throws Exception {
            mockMvc.perform(put("/api/v1/assessments/{assessmentId}", QUIZ_ID).with(as(LEARNER))
                            .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                    .andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/v1/assessments/{assessmentId}", QUIZ_ID).with(as(LEARNER)))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(assessmentService);
        }
    }

    // ================================================================== helpers

    private static org.springframework.test.web.servlet.request.RequestPostProcessor as(CurrentUser user) {
        return asUser(user.userId(), user.role());
    }

    private static AssessmentResponse quiz(AssessmentStatus status, boolean showCorrect) {
        Boolean correct = showCorrect ? Boolean.TRUE : null;
        Boolean wrong = showCorrect ? Boolean.FALSE : null;
        return new AssessmentResponse(QUIZ_ID, COURSE_ID, "Java Basics Quiz", "Week 1", 70L, 3L, 15L, null,
                status, status == AssessmentStatus.PUBLISHED, 2L,
                status == AssessmentStatus.DRAFT ? null : OffsetDateTime.parse("2026-12-01T09:00:00Z"),
                List.of(new QuestionView(10L, "Which type holds whole numbers?", QuestionType.SINGLE_CHOICE, 2L, 1L,
                        List.of(new OptionView(20L, "int", 1L, correct), new OptionView(21L, "String", 2L, wrong)))));
    }

    private static AssessmentSummaryResponse summary() {
        return new AssessmentSummaryResponse(QUIZ_ID, COURSE_ID, "Java Basics Quiz", AssessmentStatus.PUBLISHED, true,
                70L, 3L, 15L, null, 1, 2L, OffsetDateTime.parse("2026-12-01T09:00:00Z"));
    }
}
