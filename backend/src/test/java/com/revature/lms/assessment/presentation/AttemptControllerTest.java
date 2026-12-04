package com.revature.lms.assessment.presentation;

import com.revature.lms.assessment.application.dto.AssessmentResponse;
import com.revature.lms.assessment.application.dto.AttemptResultResponse;
import com.revature.lms.assessment.application.dto.AttemptResultResponse.AnswerResult;
import com.revature.lms.assessment.application.dto.AttemptStartResponse;
import com.revature.lms.assessment.application.dto.SubmitAttemptRequest;
import com.revature.lms.assessment.application.service.AttemptService;
import com.revature.lms.assessment.application.service.CurrentUser;
import com.revature.lms.assessment.config.AssessmentSecurityConfig;
import com.revature.lms.assessment.domain.enums.AssessmentStatus;
import com.revature.lms.assessment.domain.enums.AttemptStatus;
import com.revature.lms.assessment.domain.enums.UserRole;
import com.revature.lms.assessment.exception.AssessmentAccessDeniedException;
import com.revature.lms.assessment.exception.AttemptExpiredException;
import com.revature.lms.assessment.exception.InvalidAnswerException;
import com.revature.lms.assessment.exception.MaxAttemptsReachedException;
import com.revature.lms.assessment.security.JwtCurrentUserProvider;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.OffsetDateTime;
import java.util.List;

import static com.revature.lms.assessment.presentation.WebTestSupport.asUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** MockMvc tests for AttemptController: starting, submitting and reading attempts over HTTP. */
@WebMvcTest(controllers = AttemptController.class)
@Import({AssessmentSecurityConfig.class, JwtCurrentUserProvider.class})
@TestPropertySource(properties = {WebTestSupport.SECRET_PROPERTY, WebTestSupport.ISSUER_PROPERTY})
@ActiveProfiles("test")
class AttemptControllerTest {

    private static final long QUIZ_ID = 50L;
    private static final long ATTEMPT_ID = 900L;
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-03T10:00:00Z");
    private static final CurrentUser OWNER = new CurrentUser(5L, UserRole.TRAINER);
    private static final CurrentUser LEARNER = new CurrentUser(7L, UserRole.LEARNER);
    private static final CurrentUser ADMIN = new CurrentUser(1L, UserRole.ADMIN);

    private static final String ANSWERS = """
            { "answers": [ { "questionId": 10, "selectedOptionId": 20 }, { "questionId": 11, "selectedOptionId": 23 } ] }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AttemptService attemptService;

    // ================================================================== start

    @Nested
    class Start {

        @Test
        void newAttemptIs201WithItsLocationAndServerDeadline() throws Exception {
            when(attemptService.start(QUIZ_ID, LEARNER)).thenReturn(started(false));

            mockMvc.perform(post("/api/v1/assessments/{assessmentId}/attempts", QUIZ_ID).with(as(LEARNER)))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location", "http://localhost/api/v1/attempts/" + ATTEMPT_ID))
                    .andExpect(jsonPath("$.attemptId").value(ATTEMPT_ID))
                    .andExpect(jsonPath("$.attemptNumber").value(1))
                    .andExpect(jsonPath("$.deadlineAt").value("2026-12-03T10:15:00Z"))
                    .andExpect(jsonPath("$.resumed").value(false));
        }

        @Test
        void resumingTheOpenAttemptIs200NotANewResource() throws Exception {
            when(attemptService.start(QUIZ_ID, LEARNER)).thenReturn(started(true));

            mockMvc.perform(post("/api/v1/assessments/{assessmentId}/attempts", QUIZ_ID).with(as(LEARNER)))
                    .andExpect(status().isOk())
                    .andExpect(header().doesNotExist("Location"))
                    .andExpect(jsonPath("$.resumed").value(true));
        }

        @Test
        void noAttemptsLeftIs409() throws Exception {
            when(attemptService.start(QUIZ_ID, LEARNER)).thenThrow(new MaxAttemptsReachedException(3));

            mockMvc.perform(post("/api/v1/assessments/{assessmentId}/attempts", QUIZ_ID).with(as(LEARNER)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("MAX_ATTEMPTS_REACHED"));
        }

        @Test
        void notEnrolledIs403() throws Exception {
            when(attemptService.start(QUIZ_ID, LEARNER)).thenThrow(AssessmentAccessDeniedException.notEnrolled());

            mockMvc.perform(post("/api/v1/assessments/{assessmentId}/attempts", QUIZ_ID).with(as(LEARNER)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("NOT_ENROLLED"));
        }

        @Test
        void trainersAndAdminsCannotStartAttempts() throws Exception {
            mockMvc.perform(post("/api/v1/assessments/{assessmentId}/attempts", QUIZ_ID).with(as(OWNER)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
            mockMvc.perform(post("/api/v1/assessments/{assessmentId}/attempts", QUIZ_ID).with(as(ADMIN)))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(attemptService);
        }
    }

    // ================================================================== submit

    @Nested
    class Submit {

        @Test
        void submittingReturnsTheGradedResult() throws Exception {
            when(attemptService.submit(eq(ATTEMPT_ID), any(SubmitAttemptRequest.class), eq(LEARNER))).thenReturn(result());

            mockMvc.perform(post("/api/v1/attempts/{attemptId}/submit", ATTEMPT_ID).with(as(LEARNER))
                            .contentType(MediaType.APPLICATION_JSON).content(ANSWERS))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("SUBMITTED"))
                    .andExpect(jsonPath("$.score").value(100))
                    .andExpect(jsonPath("$.passed").value(true))
                    .andExpect(jsonPath("$.answers[0].correct").value(true));
        }

        @Test
        void theAnswersReachTheServiceUnchanged() throws Exception {
            when(attemptService.submit(eq(ATTEMPT_ID), any(), eq(LEARNER))).thenReturn(result());

            mockMvc.perform(post("/api/v1/attempts/{attemptId}/submit", ATTEMPT_ID).with(as(LEARNER))
                    .contentType(MediaType.APPLICATION_JSON).content(ANSWERS));

            ArgumentCaptor<SubmitAttemptRequest> body = ArgumentCaptor.forClass(SubmitAttemptRequest.class);
            verify(attemptService).submit(eq(ATTEMPT_ID), body.capture(), eq(LEARNER));
            assertThat(body.getValue().answers()).containsExactly(
                    new SubmitAttemptRequest.Answer(10L, 20L), new SubmitAttemptRequest.Answer(11L, 23L));
        }

        @Test
        void answersListIsRequired() throws Exception {
            mockMvc.perform(post("/api/v1/attempts/{attemptId}/submit", ATTEMPT_ID).with(as(LEARNER))
                            .contentType(MediaType.APPLICATION_JSON).content("{ }"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("answers"));
            verifyNoInteractions(attemptService);
        }

        @Test
        void eachAnswerNeedsAnOptionOrCode() throws Exception {
            // Since CODING questions, an answer is an option OR code - exactly one of them.
            mockMvc.perform(post("/api/v1/attempts/{attemptId}/submit", ATTEMPT_ID).with(as(LEARNER))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{ \"answers\": [ { \"questionId\": 10 } ] }"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("answers[0].optionOrCode"));
        }

        @Test
        void anAnswerCannotHaveBothAnOptionAndCode() throws Exception {
            mockMvc.perform(post("/api/v1/attempts/{attemptId}/submit", ATTEMPT_ID).with(as(LEARNER))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{ \"answers\": [ { \"questionId\": 10, \"selectedOptionId\": 20, \"code\": \"x\" } ] }"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("answers[0].optionOrCode"));
        }

        @Test
        void tooLateIs409TimeExpired() throws Exception {
            when(attemptService.submit(eq(ATTEMPT_ID), any(), eq(LEARNER))).thenThrow(new AttemptExpiredException());

            mockMvc.perform(post("/api/v1/attempts/{attemptId}/submit", ATTEMPT_ID).with(as(LEARNER))
                            .contentType(MediaType.APPLICATION_JSON).content(ANSWERS))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("ATTEMPT_TIME_EXPIRED"));
        }

        @Test
        void answerFromAnotherQuestionIs400() throws Exception {
            when(attemptService.submit(eq(ATTEMPT_ID), any(), eq(LEARNER)))
                    .thenThrow(new InvalidAnswerException("Option 23 does not belong to question 10."));

            mockMvc.perform(post("/api/v1/attempts/{attemptId}/submit", ATTEMPT_ID).with(as(LEARNER))
                            .contentType(MediaType.APPLICATION_JSON).content(ANSWERS))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_ANSWER"));
        }

        @Test
        void someoneElsesAttemptIs403() throws Exception {
            CurrentUser other = new CurrentUser(8L, UserRole.LEARNER);
            when(attemptService.submit(eq(ATTEMPT_ID), any(), eq(other)))
                    .thenThrow(AssessmentAccessDeniedException.notAttemptOwner());

            mockMvc.perform(post("/api/v1/attempts/{attemptId}/submit", ATTEMPT_ID).with(as(other))
                            .contentType(MediaType.APPLICATION_JSON).content(ANSWERS))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("NOT_ATTEMPT_OWNER"));
        }

        @Test
        void trainersCannotSubmit() throws Exception {
            mockMvc.perform(post("/api/v1/attempts/{attemptId}/submit", ATTEMPT_ID).with(as(OWNER))
                            .contentType(MediaType.APPLICATION_JSON).content(ANSWERS))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
            verifyNoInteractions(attemptService);
        }
    }

    // ================================================================== read

    @Nested
    class Read {

        @Test
        void learnersOwnHistory() throws Exception {
            when(attemptService.myAttempts(QUIZ_ID, LEARNER)).thenReturn(List.of(result()));

            mockMvc.perform(get("/api/v1/assessments/{assessmentId}/attempts/me", QUIZ_ID).with(as(LEARNER)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].attemptId").value(ATTEMPT_ID));
        }

        @Test
        void historyIsForLearnersOnly() throws Exception {
            mockMvc.perform(get("/api/v1/assessments/{assessmentId}/attempts/me", QUIZ_ID).with(as(OWNER)))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(attemptService);
        }

        @Test
        void oneAttemptForAnyRoleTheServiceAllows() throws Exception {
            when(attemptService.getAttempt(ATTEMPT_ID, OWNER)).thenReturn(result());

            mockMvc.perform(get("/api/v1/attempts/{attemptId}", ATTEMPT_ID).with(as(OWNER)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.userId").value(7));
        }

        @Test
        void trainerListIsPagedNewestFirst() throws Exception {
            when(attemptService.attemptsForAssessment(eq(QUIZ_ID), any(Pageable.class), eq(OWNER)))
                    .thenReturn(new PageImpl<>(List.of(result()), PageRequest.of(1, 10), 11));

            mockMvc.perform(get("/api/v1/assessments/{assessmentId}/attempts", QUIZ_ID).with(as(OWNER))
                            .param("page", "1").param("size", "10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].attemptId").value(ATTEMPT_ID))
                    .andExpect(jsonPath("$.page").value(1))
                    .andExpect(jsonPath("$.size").value(10))
                    .andExpect(jsonPath("$.totalElements").value(11))
                    .andExpect(jsonPath("$.totalPages").value(2));

            verify(attemptService).attemptsForAssessment(QUIZ_ID, PageRequest.of(1, 10), OWNER);
        }

        @Test
        void pageDefaultsToFirst20() throws Exception {
            when(attemptService.attemptsForAssessment(eq(QUIZ_ID), any(Pageable.class), eq(ADMIN)))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

            mockMvc.perform(get("/api/v1/assessments/{assessmentId}/attempts", QUIZ_ID).with(as(ADMIN)))
                    .andExpect(status().isOk());

            verify(attemptService).attemptsForAssessment(QUIZ_ID, PageRequest.of(0, 20), ADMIN);
        }

        @Test
        void pageSizeOver100OrNegativePageIs400() throws Exception {
            mockMvc.perform(get("/api/v1/assessments/{assessmentId}/attempts", QUIZ_ID).with(as(OWNER)).param("size", "101"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
            mockMvc.perform(get("/api/v1/assessments/{assessmentId}/attempts", QUIZ_ID).with(as(OWNER)).param("page", "-1"))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(attemptService);
        }

        @Test
        void learnersCannotSeeEveryonesAttempts() throws Exception {
            mockMvc.perform(get("/api/v1/assessments/{assessmentId}/attempts", QUIZ_ID).with(as(LEARNER)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
            verifyNoInteractions(attemptService);
        }
    }

    // ================================================================== helpers

    private static RequestPostProcessor as(CurrentUser user) {
        return asUser(user.userId(), user.role());
    }

    private static AttemptStartResponse started(boolean resumed) {
        AssessmentResponse quiz = new AssessmentResponse(QUIZ_ID, 100L, "Java Basics Quiz", null, 70L, 3L, 15L, null,
                AssessmentStatus.PUBLISHED, true, 3L, NOW.minusDays(2), List.of());
        return new AttemptStartResponse(ATTEMPT_ID, QUIZ_ID, 1L, 3L, NOW, NOW.plusMinutes(15), resumed, quiz);
    }

    private static AttemptResultResponse result() {
        return new AttemptResultResponse(ATTEMPT_ID, QUIZ_ID, 7L, 1L, AttemptStatus.SUBMITTED, NOW.minusMinutes(5),
                NOW.plusMinutes(10), NOW, 100L, 3L, 3L, 70L, true,
                List.of(new AnswerResult(10L, 20L, true, 2L), new AnswerResult(11L, 23L, true, 1L)));
    }
}
