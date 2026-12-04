package com.revature.lms.assessment.presentation;

import com.revature.lms.assessment.application.dto.AssessmentResponse;
import com.revature.lms.assessment.application.dto.AssessmentResponse.QuestionView;
import com.revature.lms.assessment.application.dto.AssessmentResponse.TestCaseView;
import com.revature.lms.assessment.application.dto.RunCodeRequest;
import com.revature.lms.assessment.application.dto.RunSamplesResponse;
import com.revature.lms.assessment.application.dto.RunSamplesResponse.SampleResult;
import com.revature.lms.assessment.application.dto.SubmitAttemptRequest;
import com.revature.lms.assessment.application.service.AssessmentService;
import com.revature.lms.assessment.application.service.AttemptService;
import com.revature.lms.assessment.application.service.CurrentUser;
import com.revature.lms.assessment.coding.RunOutcome;
import com.revature.lms.assessment.config.AssessmentSecurityConfig;
import com.revature.lms.assessment.domain.enums.AssessmentStatus;
import com.revature.lms.assessment.domain.enums.CodeLanguage;
import com.revature.lms.assessment.domain.enums.QuestionType;
import com.revature.lms.assessment.domain.enums.UserRole;
import com.revature.lms.assessment.exception.CodingDisabledException;
import com.revature.lms.assessment.security.JwtCurrentUserProvider;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP side of CODING questions: "Run samples", code in submit, and what a learner's JSON contains. */
@WebMvcTest(controllers = {AttemptController.class, AssessmentController.class})
@Import({AssessmentSecurityConfig.class, JwtCurrentUserProvider.class})
@TestPropertySource(properties = {WebTestSupport.SECRET_PROPERTY, WebTestSupport.ISSUER_PROPERTY})
@ActiveProfiles("test")
class CodingEndpointsTest {

    private static final long QUIZ_ID = 50L;
    private static final long ATTEMPT_ID = 900L;
    private static final long QUESTION_ID = 12L;
    private static final CurrentUser OWNER = new CurrentUser(5L, UserRole.TRAINER);
    private static final CurrentUser LEARNER = new CurrentUser(7L, UserRole.LEARNER);
    private static final String RUN_URL = "/api/v1/attempts/{attemptId}/questions/{questionId}/run";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AttemptService attemptService;

    @MockitoBean
    private AssessmentService assessmentService;

    @Test
    void aLearnerRunsTheSampleTests() throws Exception {
        when(attemptService.runSamples(eq(ATTEMPT_ID), eq(QUESTION_ID), any(RunCodeRequest.class), eq(LEARNER)))
                .thenReturn(new RunSamplesResponse(true, null,
                        List.of(new SampleResult(1, "Ada", "Hello, Ada", "Hello, Ada\n", true, RunOutcome.OK))));

        mockMvc.perform(post(RUN_URL, ATTEMPT_ID, QUESTION_ID).with(as(LEARNER))
                        .contentType(MediaType.APPLICATION_JSON).content("{ \"code\": \"public class Main {}\" }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compiled").value(true))
                .andExpect(jsonPath("$.results[0].input").value("Ada"))
                .andExpect(jsonPath("$.results[0].passed").value(true))
                .andExpect(jsonPath("$.results[0].outcome").value("OK"));
    }

    @Test
    void trainersCannotRunLearnerCode() throws Exception {
        mockMvc.perform(post(RUN_URL, ATTEMPT_ID, QUESTION_ID).with(as(OWNER))
                        .contentType(MediaType.APPLICATION_JSON).content("{ \"code\": \"x\" }"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        verifyNoInteractions(attemptService);
    }

    @Test
    void codeIsRequiredAndLimitedInSize() throws Exception {
        mockMvc.perform(post(RUN_URL, ATTEMPT_ID, QUESTION_ID).with(as(LEARNER))
                        .contentType(MediaType.APPLICATION_JSON).content("{ \"code\": \"  \" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("code"));

        String huge = "x".repeat(20_001);
        mockMvc.perform(post(RUN_URL, ATTEMPT_ID, QUESTION_ID).with(as(LEARNER))
                        .contentType(MediaType.APPLICATION_JSON).content("{ \"code\": \"" + huge + "\" }"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(attemptService);
    }

    @Test
    void whenCodingIsDisabledTheServerSays503() throws Exception {
        when(attemptService.runSamples(eq(ATTEMPT_ID), eq(QUESTION_ID), any(), eq(LEARNER)))
                .thenThrow(new CodingDisabledException());

        mockMvc.perform(post(RUN_URL, ATTEMPT_ID, QUESTION_ID).with(as(LEARNER))
                        .contentType(MediaType.APPLICATION_JSON).content("{ \"code\": \"x\" }"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("CODING_DISABLED"));
    }

    @Test
    void submittedCodeReachesTheService() throws Exception {
        mockMvc.perform(post("/api/v1/attempts/{attemptId}/submit", ATTEMPT_ID).with(as(LEARNER))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"answers\": [ { \"questionId\": 12, \"code\": \"class Main {}\" }, "
                        + "{ \"questionId\": 10, \"selectedOptionId\": 20 } ] }"));

        ArgumentCaptor<SubmitAttemptRequest> body = ArgumentCaptor.forClass(SubmitAttemptRequest.class);
        verify(attemptService).submit(eq(ATTEMPT_ID), body.capture(), eq(LEARNER));
        assertThat(body.getValue().answers()).containsExactly(
                new SubmitAttemptRequest.Answer(12L, null, "class Main {}"), new SubmitAttemptRequest.Answer(10L, 20L));
    }

    @Test
    void aLearnersJsonHasSampleTestsButNoTestCasesKey() throws Exception {
        QuestionView coding = new QuestionView(12L, "Greet", QuestionType.CODING, 9L, 1L, List.of(),
                CodeLanguage.JAVA, "public class Main {}", List.of(new TestCaseView("Ada", "Hello, Ada", null)), 2, null);
        when(assessmentService.getById(QUIZ_ID, LEARNER)).thenReturn(new AssessmentResponse(QUIZ_ID, 100L, "Coding",
                null, 70L, 3L, null, null, AssessmentStatus.PUBLISHED, true, 9L, null, List.of(coding)));

        mockMvc.perform(get("/api/v1/assessments/{id}", QUIZ_ID).with(as(LEARNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].type").value("CODING"))
                .andExpect(jsonPath("$.questions[0].language").value("JAVA"))
                .andExpect(jsonPath("$.questions[0].sampleTests[0].input").value("Ada"))
                .andExpect(jsonPath("$.questions[0].sampleTests[0].sample").doesNotExist())
                .andExpect(jsonPath("$.questions[0].hiddenTestCount").value(2))
                .andExpect(jsonPath("$.questions[0].testCases").doesNotExist());
    }

    private static RequestPostProcessor as(CurrentUser user) {
        return asUser(user.userId(), user.role());
    }
}
