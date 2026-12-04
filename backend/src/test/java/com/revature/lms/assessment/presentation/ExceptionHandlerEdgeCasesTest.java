package com.revature.lms.assessment.presentation;

import com.revature.lms.assessment.application.dto.SubmitAttemptRequest;
import com.revature.lms.assessment.application.service.AssessmentService;
import com.revature.lms.assessment.application.service.AttemptService;
import com.revature.lms.assessment.application.service.CurrentUser;
import com.revature.lms.assessment.config.AssessmentSecurityConfig;
import com.revature.lms.assessment.domain.enums.UserRole;
import com.revature.lms.assessment.security.JwtCurrentUserProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static com.revature.lms.assessment.presentation.WebTestSupport.asUser;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Error JSON for the less common cases: wrong method, wrong content type, and security exceptions thrown later. */
@WebMvcTest(controllers = {AttemptController.class, AssessmentController.class})
@Import({AssessmentSecurityConfig.class, JwtCurrentUserProvider.class})
@TestPropertySource(properties = {WebTestSupport.SECRET_PROPERTY, WebTestSupport.ISSUER_PROPERTY})
@ActiveProfiles("test")
class ExceptionHandlerEdgeCasesTest {

    private static final CurrentUser LEARNER = new CurrentUser(7L, UserRole.LEARNER);
    private static final String SUBMIT = "/api/v1/attempts/900/submit";
    private static final String BODY = "{ \"answers\": [] }";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AttemptService attemptService;

    @MockitoBean
    private AssessmentService assessmentService;

    @Test
    void aWrongHttpMethodIs405() throws Exception {
        // KNOWN GAP: the body is empty, not our error JSON. Spring rejects the method before a controller is
        // chosen, so the controller-scoped AssessmentExceptionHandler.handleMethod never runs.
        mockMvc.perform(delete(SUBMIT).with(asUser(7L, UserRole.LEARNER)))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void aBodyThatIsNotJsonIs415() throws Exception {
        mockMvc.perform(post(SUBMIT).with(asUser(7L, UserRole.LEARNER))
                        .contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void anAuthenticationProblemFoundLaterIs401() throws Exception {
        when(attemptService.submit(eq(900L), any(SubmitAttemptRequest.class), eq(LEARNER)))
                .thenThrow(new BadCredentialsException("bad"));

        mockMvc.perform(post(SUBMIT).with(asUser(7L, UserRole.LEARNER))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void anAccessProblemFoundLaterIs403() throws Exception {
        when(attemptService.submit(eq(900L), any(SubmitAttemptRequest.class), eq(LEARNER)))
                .thenThrow(new AccessDeniedException("no"));

        mockMvc.perform(post(SUBMIT).with(asUser(7L, UserRole.LEARNER))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }
}
