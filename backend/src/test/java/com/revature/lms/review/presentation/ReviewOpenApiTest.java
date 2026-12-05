package com.revature.lms.review.presentation;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Every review endpoint is in Swagger with bearerAuth and 400/401/403/404/409 documented. */
class ReviewOpenApiTest extends ReviewWebTestSupport {

    /** path -> HTTP methods */
    private static final Map<String, List<String>> ENDPOINTS = Map.of(
            "/api/v1/enrolments/{enrolmentId}/reviews", List.of("post"),
            "/api/v1/reviews/me", List.of("get"),
            "/api/v1/reviews/me/enrolments", List.of("get"),
            "/api/v1/reviews/{reviewId}", List.of("put", "delete"),
            "/api/v1/courses/{courseId}/reviews", List.of("get"),
            "/api/v1/courses/{courseId}/rating-summary", List.of("get"),
            "/api/v1/reviews/moderation", List.of("get"),
            "/api/v1/reviews/moderation/stats", List.of("get"),
            "/api/v1/reviews/{reviewId}/approve", List.of("patch"),
            "/api/v1/reviews/{reviewId}/reject", List.of("patch"));

    @Test
    void everyReviewEndpointIsDocumentedWithJwtAndErrorResponses() throws Exception {
        MvcResult result = mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn();
        JsonNode docs = new ObjectMapper().readTree(result.getResponse().getContentAsString());

        assertThat(docs.at("/components/securitySchemes/bearerAuth/scheme").asText()).isEqualTo("bearer");
        ENDPOINTS.forEach((path, methods) -> methods.forEach(method -> {
            JsonNode op = docs.path("paths").path(path).path(method);
            assertThat(op.isMissingNode()).as(method + " " + path).isFalse();
            assertThat(op.path("security").toString()).as(method + " " + path + " security").contains("bearerAuth");
            assertThat(op.path("tags").toString()).as(method + " " + path + " tag").contains("Reviews");
            for (String code : List.of("400", "401", "403", "404", "409")) {
                assertThat(op.path("responses").has(code)).as(method + " " + path + " " + code).isTrue();
            }
            assertThat(op.path("summary").asText()).as(method + " " + path + " summary").isNotBlank();
        }));
        assertThat(docs.path("paths").path("/api/v1/reviews/trainer/courses").has("get")).isTrue();
        assertThat(docs.path("paths").path("/api/v1/reviews/trainer/courses/{courseId}").has("get")).isTrue();
        assertThat(docs.at("/components/schemas/ReviewErrorResponse/properties").has("traceId")).isTrue();
    }
}
