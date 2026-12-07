package com.revature.lms.review.trainerfeedback.integration;

import com.revature.lms.identity.domain.enums.RoleName;
import com.revature.lms.notification.Notification;
import com.revature.lms.notification.NotificationRepository;
import com.revature.lms.notification.NotificationType;
import com.revature.lms.review.presentation.ReviewWebTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The whole private trainer feedback story through the real HTTP API, nothing mocked:
 * trainer requests feedback -> M6 notifies the course's learners -> learners answer once (outsiders 403,
 * duplicates 409) -> trainer sees only a count until 3 answers, then anonymous averages and comments ->
 * admin sees insights (low average = Needs attention) and the names -> trainer closes -> late answer 409.
 * Runs on H2 (TrainerFeedbackFlowH2IntegrationTest) and PostgreSQL + Flyway (TrainerFeedbackFlowPostgresIntegrationTest).
 */
abstract class TrainerFeedbackFlowScenario extends ReviewWebTestSupport {

    static final String BASE = "/api/v1/trainer-feedback";
    static final long JAVA = 201L;   // Tara's course
    static final long REACT = 203L;  // Omar's course

    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    private NotificationRepository notifications;

    private final ObjectMapper json = new ObjectMapper();

    private Long omar;
    private Long learner3;
    private Long learner4;
    private Long outsider;
    private Long cancelled;

    /** Make sure monolith.course and monolith.enrollment exist (H2 needs a script; Postgres has V1). */
    protected abstract void ensureForeignTables();

    @BeforeEach
    void seed() {
        ensureForeignTables();
        jdbc.update("DELETE FROM monolith.trainer_feedback_response");
        jdbc.update("DELETE FROM monolith.trainer_feedback_request");
        jdbc.update("DELETE FROM monolith.review");
        jdbc.update("DELETE FROM monolith.enrollment");
        jdbc.update("DELETE FROM monolith.course");
        omar = createUser("omar@lms.test", "Omar", "Owens", RoleName.TRAINER);
        learner3 = createUser("lena@lms.test", "Lena", "Third", RoleName.LEARNER);
        learner4 = createUser("liam@lms.test", "Liam", "Fourth", RoleName.LEARNER);
        outsider = createUser("otto@lms.test", "Otto", "Outsider", RoleName.LEARNER);
        cancelled = createUser("cara@lms.test", "Cara", "Cancelled", RoleName.LEARNER);
        jdbc.update("INSERT INTO monolith.course (course_id, trainer_id, name, status, is_active) VALUES (?, ?, 'Java Fundamentals', 'AVAILABLE', TRUE)",
                JAVA, ids.get(RoleName.TRAINER));
        jdbc.update("INSERT INTO monolith.course (course_id, trainer_id, name, status, is_active) VALUES (?, ?, 'React Basics', 'AVAILABLE', TRUE)",
                REACT, omar);
        enrol(2001, ids.get(RoleName.LEARNER), "COMPLETED");
        enrol(2002, otherLearnerId, "ACTIVE");
        enrol(2003, learner3, "COMPLETED");
        enrol(2004, learner4, "ACTIVE");
        enrol(2005, cancelled, "CANCELLED");
    }

    /** COMPLETED enrolments get a completed_at (M4's V7 check ck_enrollment_completed_at requires it on PostgreSQL). */
    private void enrol(long id, Long user, String status) {
        jdbc.update("INSERT INTO monolith.enrollment (enrollment_id, user_id, course_id, status, completed_at) "
                + "VALUES (?, ?, ?, ?, CASE WHEN ? = 'COMPLETED' THEN CURRENT_TIMESTAMP END)", id, user, JAVA, status, status);
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, Long userId, RoleName role) {
        return request.header(HttpHeaders.AUTHORIZATION, bearerFor(userId, role));
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, RoleName role) {
        return request.header(HttpHeaders.AUTHORIZATION, bearer(role));
    }

    private MockHttpServletRequestBuilder answer(long requestId, Long learner, String body) {
        return as(post(BASE + "/learner/requests/{id}/responses", requestId), learner, RoleName.LEARNER)
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    void trainerAsksLearnersAnswerAnonymouslyAndAdminSeesInsights() throws Exception {
        Long tara = ids.get(RoleName.TRAINER);
        Long leo = ids.get(RoleName.LEARNER);

        // 1. trainer's courses: no open request yet; only own courses listed
        mockMvc.perform(as(get(BASE + "/trainer/courses"), RoleName.TRAINER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].courseId").value(JAVA))
                .andExpect(jsonPath("$[0].openRequestId").doesNotExist());

        // 2. request feedback -> 201; second open request 409; someone else's course 403
        MvcResult created = mockMvc.perform(as(post(BASE + "/trainer/requests"), RoleName.TRAINER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"courseId\":" + JAVA + ",\"message\":\"How was week 1?\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.courseName").value("Java Fundamentals"))
                .andReturn();
        long requestId = json.readTree(created.getResponse().getContentAsString()).get("requestId").asLong();
        mockMvc.perform(as(post(BASE + "/trainer/requests"), RoleName.TRAINER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"courseId\":" + JAVA + "}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FEEDBACK_REQUEST_ALREADY_OPEN"));
        mockMvc.perform(as(post(BASE + "/trainer/requests"), RoleName.TRAINER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"courseId\":" + REACT + "}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("NOT_COURSE_TRAINER"));
        mockMvc.perform(as(get(BASE + "/trainer/courses"), RoleName.TRAINER))
                .andExpect(jsonPath("$[0].openRequestId").value(requestId));

        // 3. M6 saved a notification for every ACTIVE/COMPLETED learner of the course (not cancelled, not outsiders)
        Set<Long> notified = notifications.findAll().stream()
                .filter(n -> n.getNotificationType() == NotificationType.SYSTEM)
                .map(Notification::getRecipientId).collect(Collectors.toSet());
        assertThat(notified).containsExactlyInAnyOrder(leo, otherLearnerId, learner3, learner4);

        // 4. learner sees the open request
        mockMvc.perform(as(get(BASE + "/learner/requests"), RoleName.LEARNER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].requestId").value(requestId))
                .andExpect(jsonPath("$[0].trainerName").value("Tara T."))
                .andExpect(jsonPath("$[0].answered").value(false));
        mockMvc.perform(as(get(BASE + "/learner/requests"), outsider, RoleName.LEARNER))
                .andExpect(jsonPath("$.length()").value(0));

        // 5. not enrolled / cancelled -> 403
        mockMvc.perform(answer(requestId, outsider, "{\"overall\":1}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("NOT_ENROLLED_IN_COURSE"));
        mockMvc.perform(answer(requestId, cancelled, "{\"overall\":1}"))
                .andExpect(status().isForbidden());

        // 6. learner answers once
        mockMvc.perform(answer(requestId, leo, "{\"overall\":2,\"clarity\":2,\"pace\":1,\"helpfulness\":3,\"engagement\":2,\"comment\":\"Too fast for me\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Thanks, your feedback is anonymous to your trainer."));
        mockMvc.perform(answer(requestId, leo, "{\"overall\":5}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_FEEDBACK"));

        // 7. below 3 answers the trainer sees only the count; another trainer is 403
        mockMvc.perform(as(get(BASE + "/trainer/requests/{id}/results", requestId), RoleName.TRAINER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responseCount").value(1))
                .andExpect(jsonPath("$.resultsAvailable").value(false))
                .andExpect(jsonPath("$.averages").doesNotExist())
                .andExpect(jsonPath("$.comments.length()").value(0));
        mockMvc.perform(as(get(BASE + "/trainer/requests/{id}/results", requestId), omar, RoleName.TRAINER))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("NOT_REQUEST_OWNER"));

        // 8. two more answers -> anonymous averages and comments
        mockMvc.perform(answer(requestId, otherLearnerId, "{\"overall\":3,\"clarity\":3,\"comment\":\"Good examples\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(answer(requestId, learner3, "{\"overall\":2}")).andExpect(status().isCreated());
        MvcResult results = mockMvc.perform(as(get(BASE + "/trainer/requests/{id}/results", requestId), RoleName.TRAINER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responseCount").value(3))
                .andExpect(jsonPath("$.resultsAvailable").value(true))
                .andExpect(jsonPath("$.averages.overall").value(2.3))
                .andExpect(jsonPath("$.averages.clarity").value(2.5))
                .andExpect(jsonPath("$.averages.pace").value(1.0))
                .andExpect(jsonPath("$.comments[0]").value("Good examples"))
                .andExpect(jsonPath("$.comments[1]").value("Too fast for me"))
                .andReturn();
        String body = results.getResponse().getContentAsString();
        assertThat(body).doesNotContain("Leo").doesNotContain("Olga").doesNotContain("Lena")
                .doesNotContain("learner").doesNotContain("@lms.test");
        mockMvc.perform(as(get(BASE + "/trainer/requests"), RoleName.TRAINER))
                .andExpect(jsonPath("$[0].responseCount").value(3));

        // 9. the learner sees "answered"; learners can never read results or insights
        mockMvc.perform(as(get(BASE + "/learner/requests"), RoleName.LEARNER)).andExpect(jsonPath("$[0].answered").value(true));
        mockMvc.perform(as(get(BASE + "/trainer/requests/{id}/results", requestId), RoleName.LEARNER)).andExpect(status().isForbidden());
        mockMvc.perform(as(get(BASE + "/admin/insights"), RoleName.LEARNER)).andExpect(status().isForbidden());

        // 10. admin: Tara needs attention (2.3 with 3 answers), Omar has no feedback; detail shows names
        mockMvc.perform(as(get(BASE + "/admin/insights"), RoleName.ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trainerId").value(tara))
                .andExpect(jsonPath("$[0].trainerName").value("Tara Trainer"))
                .andExpect(jsonPath("$[0].responseCount").value(3))
                .andExpect(jsonPath("$[0].needsAttention").value(true))
                .andExpect(jsonPath("$[1].trainerName").value("Omar Owens"))
                .andExpect(jsonPath("$[1].responseCount").value(0));
        mockMvc.perform(as(get(BASE + "/admin/insights?flaggedOnly=true&courseId=" + JAVA), RoleName.ADMIN))
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(as(get(BASE + "/admin/trainers/{id}", tara), RoleName.ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requests[0].responses.length()").value(3))
                .andExpect(jsonPath("$.requests[0].responses[?(@.learnerName == 'Leo Learner')].comment").value("Too fast for me"));

        // 11. trainer closes early -> late answer 409, learner list empty
        mockMvc.perform(as(post(BASE + "/trainer/requests/{id}/close", requestId), RoleName.TRAINER))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED"));
        mockMvc.perform(answer(requestId, learner4, "{\"overall\":5}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FEEDBACK_REQUEST_CLOSED"));
        mockMvc.perform(as(get(BASE + "/learner/requests"), RoleName.LEARNER)).andExpect(jsonPath("$.length()").value(0));

        // 12. a new request can be opened now that the old one is closed
        mockMvc.perform(as(post(BASE + "/trainer/requests"), RoleName.TRAINER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"courseId\":" + JAVA + "}"))
                .andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM monolith.trainer_feedback_request", Integer.class)).isEqualTo(2);
    }
}
