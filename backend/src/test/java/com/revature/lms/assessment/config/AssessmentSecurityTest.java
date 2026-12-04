package com.revature.lms.assessment.config;

import com.revature.lms.assessment.application.dto.AttemptStartResponse;
import com.revature.lms.assessment.application.service.AttemptService;
import com.revature.lms.assessment.application.service.CurrentUser;
import com.revature.lms.assessment.domain.enums.UserRole;
import com.revature.lms.assessment.presentation.AttemptController;
import com.revature.lms.assessment.presentation.WebTestSupport;
import com.revature.lms.assessment.security.JwtCurrentUserProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.List;

import static com.revature.lms.assessment.presentation.WebTestSupport.mintToken;
import static com.revature.lms.assessment.presentation.WebTestSupport.validLearnerToken;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The security chain with REAL signed tokens (no test shortcuts): the token is checked exactly as in
 * production - signature (HS256 + secret), expiry, issuer, then "sub" and "role".
 *
 * 401 = we don't know who you are (no token, or a bad one).
 * 403 = we know who you are, but your role may not do this.
 */
@WebMvcTest(controllers = AttemptController.class)
@Import({AssessmentSecurityConfig.class, JwtCurrentUserProvider.class})
@TestPropertySource(properties = {WebTestSupport.SECRET_PROPERTY, WebTestSupport.ISSUER_PROPERTY})
@ActiveProfiles("test")
class AssessmentSecurityTest {

    private static final String MY_HISTORY = "/api/v1/assessments/50/attempts/me";
    private static final String OTHER_SECRET =
            Base64.getEncoder().encodeToString("a-completely-different-secret-of-32-bytes!".getBytes());

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AttemptService attemptService;

    @Test
    void validTokenInTheIdentityModulesFormatIsAccepted() throws Exception {
        when(attemptService.myAttempts(50L, new CurrentUser(7L, UserRole.LEARNER))).thenReturn(List.of());

        callWith(validLearnerToken()).andExpect(status().isOk());

        // "sub" became the user id and "role" the role.
        verify(attemptService).myAttempts(50L, new CurrentUser(7L, UserRole.LEARNER));
    }

    @Test
    void noTokenIs401InOurErrorFormat() throws Exception {
        mockMvc.perform(get(MY_HISTORY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.path").value(MY_HISTORY))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.traceId").isNotEmpty());
        verifyNoInteractions(attemptService);
    }

    @Test
    void tokenSignedWithAnotherSecretIs401() throws Exception {
        expect401(mintToken(OTHER_SECRET, claims -> { }));
    }

    @Test
    void expiredTokenIs401() throws Exception {
        Instant past = Instant.now().minusSeconds(3600);
        expect401(mintToken(WebTestSupport.SECRET_BASE64, claims -> claims.issuedAt(past.minusSeconds(900)).expiresAt(past)));
    }

    @Test
    void tokenFromAnotherIssuerIs401() throws Exception {
        expect401(mintToken(WebTestSupport.SECRET_BASE64, claims -> claims.issuer("https://evil.example.com")));
    }

    @Test
    void tokenWithoutARoleIs401() throws Exception {
        expect401(mintToken(WebTestSupport.SECRET_BASE64, claims -> claims.claims(map -> map.remove("role"))));
    }

    @Test
    void tokenWithAnUnknownRoleIs401() throws Exception {
        expect401(mintToken(WebTestSupport.SECRET_BASE64, claims -> claims.claim("role", "SUPERUSER")));
    }

    @Test
    void tokenWhoseSubjectIsNotAUserIdIs401() throws Exception {
        expect401(mintToken(WebTestSupport.SECRET_BASE64, claims -> claims.subject("alice")));
    }

    @Test
    void garbageTokenIs401() throws Exception {
        expect401("not.a.jwt");
    }

    @Test
    void validTokenWithTheWrongRoleIs403NotA401() throws Exception {
        String trainerToken = mintToken(WebTestSupport.SECRET_BASE64, claims -> claims.subject("5").claim("role", "TRAINER"));

        callWith(trainerToken)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.path").value(MY_HISTORY));
        verifyNoInteractions(attemptService);
    }

    @Test
    void postsWorkWithATokenAloneBecauseThereIsNoCsrfOrSession() throws Exception {
        // Stateless JWT API: no cookie is ever issued, so CSRF protection isn't needed (and would block POSTs).
        when(attemptService.start(50L, new CurrentUser(7L, UserRole.LEARNER))).thenReturn(new AttemptStartResponse(
                900L, 50L, 1L, 3L, OffsetDateTime.now(), null, false, null));

        mockMvc.perform(post("/api/v1/assessments/50/attempts").header("Authorization", "Bearer " + validLearnerToken()))
                .andExpect(status().is2xxSuccessful())
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    private ResultActions callWith(String token) throws Exception {
        return mockMvc.perform(get(MY_HISTORY).header("Authorization", "Bearer " + token));
    }

    private void expect401(String token) throws Exception {
        callWith(token)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        verifyNoInteractions(attemptService);
    }
}
