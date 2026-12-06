package com.revature.lms.review.trainerfeedback.presentation;

import com.revature.lms.review.presentation.ReviewWebTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Every trainer feedback endpoint is in Swagger with bearerAuth and 400/401/403/404/409; admins get no write endpoint. */
class TrainerFeedbackOpenApiTest extends ReviewWebTestSupport {

    private static final Map<String, List<String>> ENDPOINTS = Map.of(
            "/api/v1/trainer-feedback/trainer/courses", List.of("get"),
            "/api/v1/trainer-feedback/trainer/requests", List.of("get", "post"),
            "/api/v1/trainer-feedback/trainer/requests/{requestId}/close", List.of("post"),
            "/api/v1/trainer-feedback/trainer/requests/{requestId}/results", List.of("get"),
            "/api/v1/trainer-feedback/learner/requests", List.of("get"),
            "/api/v1/trainer-feedback/learner/requests/{requestId}/responses", List.of("post"),
            "/api/v1/trainer-feedback/admin/insights", List.of("get"),
            "/api/v1/trainer-feedback/admin/trainers/{trainerId}", List.of("get"));

    @Test
    void everyEndpointIsDocumentedWithJwtAndErrorResponses() throws Exception {
        MvcResult result = mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn();
        JsonNode docs = new ObjectMapper().readTree(result.getResponse().getContentAsString());

        ENDPOINTS.forEach((path, methods) -> methods.forEach(method -> {
            JsonNode op = docs.path("paths").path(path).path(method);
            assertThat(op.isMissingNode()).as(method + " " + path).isFalse();
            assertThat(op.path("tags").toString()).as(method + " " + path + " tag").contains("Trainer Feedback");
            assertThat(op.path("security").toString()).as(method + " " + path + " security").contains("bearerAuth");
            for (String code : List.of("400", "401", "403", "404", "409")) {
                assertThat(op.path("responses").has(code)).as(method + " " + path + " " + code).isTrue();
            }
        }));
    }

    @Test
    void nothingCanEditOrDeleteFeedback() throws Exception {
        MvcResult result = mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn();
        JsonNode paths = new ObjectMapper().readTree(result.getResponse().getContentAsString()).path("paths");

        paths.properties().forEach(entry -> {
            if (entry.getKey().startsWith("/api/v1/trainer-feedback")) {
                assertThat(entry.getValue().has("put")).as(entry.getKey()).isFalse();
                assertThat(entry.getValue().has("patch")).as(entry.getKey()).isFalse();
                assertThat(entry.getValue().has("delete")).as(entry.getKey()).isFalse();
            }
        });
    }
}
