package com.revature.lms.assessment.presentation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Swagger: the whole application starts (test profile, H2) and the OpenAPI document lists every assessment
 * endpoint with the JWT "bearerAuth" scheme, so the Swagger UI shows an "Authorize" button for them.
 * No JWT secret is configured here - that must not stop the app from starting; calls are then simply 401.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AssessmentOpenApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void everyAssessmentEndpointIsDocumented() throws Exception {
        apiDocs()
                .andExpect(jsonPath("$.paths['/api/v1/courses/{courseId}/assessments'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/courses/{courseId}/assessments'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}/settings'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}/publish'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}/close'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}/reopen'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}/archive'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}/attempts'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}/attempts'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}/attempts/me'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/attempts/{attemptId}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/attempts/{attemptId}/submit'].post").exists());
    }

    @Test
    void theJwtBearerSchemeIsDeclaredAndRequiredByTheEndpoints() throws Exception {
        apiDocs()
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}'].get.security[0].bearerAuth").exists())
                .andExpect(jsonPath("$.paths['/api/v1/attempts/{attemptId}/submit'].post.security[0].bearerAuth").exists());
    }

    @Test
    void endpointsDocumentTheirErrorResponses() throws Exception {
        apiDocs()
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}/attempts'].post.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}/attempts'].post.responses['403']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/assessments/{assessmentId}/attempts'].post.responses['409']").exists());
    }

    @Test
    void withoutAConfiguredSecretTheAppStillStartsAndCallsAre401() throws Exception {
        mockMvc.perform(get("/api/v1/assessments/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    private ResultActions apiDocs() throws Exception {
        return mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }
}
