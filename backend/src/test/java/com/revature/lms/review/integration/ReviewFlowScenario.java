package com.revature.lms.review.integration;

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
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The whole M5 story through the real HTTP API, nothing mocked:
 * completed learner reviews -> hidden while PENDING -> admin approves -> shown on the course page and in
 * the summary -> M6 notification saved -> learner edits (PENDING again, hidden) -> admin rejects with a
 * reason -> learner sees the reason -> learner deletes and reviews again (same row reused).
 * Runs on H2 (ReviewFlowH2IntegrationTest) and on PostgreSQL with Flyway (ReviewFlowPostgresIntegrationTest).
 */
abstract class ReviewFlowScenario extends ReviewWebTestSupport {

    static final long JAVA = 101L;      // trainer's course, learner COMPLETED
    static final long SPRING = 102L;    // trainer's course, learner still ACTIVE
    static final long OTHER = 103L;     // someone else's course
    static final long COMPLETED_ENROLMENT = 1001L;
    static final long ACTIVE_ENROLMENT = 1002L;
    static final long OTHER_LEARNER_ENROLMENT = 1003L;

    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    private NotificationRepository notifications;

    private final ObjectMapper json = new ObjectMapper();

    /** Make sure monolith.course and monolith.enrollment exist (H2 needs a script; Postgres has V1). */
    protected abstract void ensureForeignTables();

    @BeforeEach
    void seedCoursesAndEnrolments() {
        ensureForeignTables();
        jdbc.update("DELETE FROM monolith.review");
        jdbc.update("DELETE FROM monolith.enrollment");
        jdbc.update("DELETE FROM monolith.course");
        Long trainer = ids.get(RoleName.TRAINER);
        Long admin = ids.get(RoleName.ADMIN);
        jdbc.update("INSERT INTO monolith.course (course_id, trainer_id, name, status, is_active) VALUES (?, ?, ?, 'AVAILABLE', TRUE)",
                JAVA, trainer, "Java Fundamentals");
        jdbc.update("INSERT INTO monolith.course (course_id, trainer_id, name, status, is_active) VALUES (?, ?, ?, 'AVAILABLE', TRUE)",
                SPRING, trainer, "Spring Boot APIs");
        jdbc.update("INSERT INTO monolith.course (course_id, trainer_id, name, status, is_active) VALUES (?, ?, ?, 'AVAILABLE', TRUE)",
                OTHER, admin, "Someone Else's Course");
        Long learner = ids.get(RoleName.LEARNER);
        jdbc.update("INSERT INTO monolith.enrollment (enrollment_id, user_id, course_id, status, completed_at) VALUES (?, ?, ?, 'COMPLETED', CURRENT_TIMESTAMP)",
                COMPLETED_ENROLMENT, learner, JAVA);
        jdbc.update("INSERT INTO monolith.enrollment (enrollment_id, user_id, course_id, status, completed_at) VALUES (?, ?, ?, 'ACTIVE', NULL)",
                ACTIVE_ENROLMENT, learner, SPRING);
        jdbc.update("INSERT INTO monolith.enrollment (enrollment_id, user_id, course_id, status, completed_at) VALUES (?, ?, ?, 'COMPLETED', CURRENT_TIMESTAMP)",
                OTHER_LEARNER_ENROLMENT, otherLearnerId, JAVA);
    }

    private String as(RoleName role) {
        return bearer(role);
    }

    private List<Notification> reviewNotificationsOfLearner() {
        Long learner = ids.get(RoleName.LEARNER);
        return notifications.findAll().stream()
                .filter(n -> learner.equals(n.getRecipientId()) && n.getNotificationType() == NotificationType.REVIEW_MODERATED)
                .toList();
    }

    @Test
    void learnerReviewsAdminModeratesAndTheCoursePageUpdates() throws Exception {
        String body = "{\"rating\":5,\"comment\":\"Clear explanations and great labs.\"}";

        // 0. the learner's list: completed course can be reviewed, the ACTIVE one cannot (shown greyed out)
        mockMvc.perform(get("/api/v1/reviews/eligible").header(HttpHeaders.AUTHORIZATION, as(RoleName.LEARNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].enrolmentId").value(COMPLETED_ENROLMENT))
                .andExpect(jsonPath("$[0].courseName").value("Java Fundamentals"))
                .andExpect(jsonPath("$[0].trainerName").value("Tara T."))
                .andExpect(jsonPath("$[0].canReview").value(true))
                .andExpect(jsonPath("$[1].enrolmentId").value(ACTIVE_ENROLMENT))
                .andExpect(jsonPath("$[1].enrolmentStatus").value("ACTIVE"))
                .andExpect(jsonPath("$[1].canReview").value(false));

        // 1. completed learner writes a review -> 201 PENDING
        MvcResult created = mockMvc.perform(post("/api/v1/enrolments/{id}/reviews", COMPLETED_ENROLMENT)
                        .header(HttpHeaders.AUTHORIZATION, as(RoleName.LEARNER))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.courseId").value(JAVA))
                .andExpect(jsonPath("$.courseName").value("Java Fundamentals"))
                .andExpect(jsonPath("$.reviewerName").value("Leo L."))
                .andReturn();
        long reviewId = json.readTree(created.getResponse().getContentAsString()).get("reviewId").asLong();

        // 2. rules: duplicate 409, not completed 403, not owner 403, missing 404
        mockMvc.perform(post("/api/v1/enrolments/{id}/reviews", COMPLETED_ENROLMENT)
                        .header(HttpHeaders.AUTHORIZATION, as(RoleName.LEARNER)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_REVIEW"));
        mockMvc.perform(post("/api/v1/enrolments/{id}/reviews", ACTIVE_ENROLMENT)
                        .header(HttpHeaders.AUTHORIZATION, as(RoleName.LEARNER)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ENROLMENT_NOT_COMPLETED"));
        mockMvc.perform(post("/api/v1/enrolments/{id}/reviews", OTHER_LEARNER_ENROLMENT)
                        .header(HttpHeaders.AUTHORIZATION, as(RoleName.LEARNER)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("NOT_ENROLMENT_OWNER"));
        mockMvc.perform(post("/api/v1/enrolments/{id}/reviews", 9999)
                        .header(HttpHeaders.AUTHORIZATION, as(RoleName.LEARNER)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ENROLMENT_NOT_FOUND"));

        // 3. PENDING is not public yet
        mockMvc.perform(get("/api/v1/courses/{id}/reviews", JAVA))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/v1/courses/{id}/rating-summary", JAVA))
                .andExpect(jsonPath("$.reviewCount").value(0)).andExpect(jsonPath("$.averageRating").value(0.0));

        // 4. the course moved to "already reviewed"
        mockMvc.perform(get("/api/v1/reviews/eligible").header(HttpHeaders.AUTHORIZATION, as(RoleName.LEARNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].canReview").value(false))
                .andExpect(jsonPath("$[0].reviewId").value(reviewId))
                .andExpect(jsonPath("$[0].reviewStatus").value("PENDING"));

        // 5. admin queue + stats, then approve
        mockMvc.perform(get("/api/v1/reviews/moderation").header(HttpHeaders.AUTHORIZATION, as(RoleName.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].reviewId").value(reviewId));
        mockMvc.perform(get("/api/v1/reviews/moderation/stats").header(HttpHeaders.AUTHORIZATION, as(RoleName.ADMIN)))
                .andExpect(jsonPath("$.pending").value(1)).andExpect(jsonPath("$.total").value(1));
        mockMvc.perform(patch("/api/v1/reviews/{id}/approve", reviewId).header(HttpHeaders.AUTHORIZATION, as(RoleName.ADMIN)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        mockMvc.perform(patch("/api/v1/reviews/{id}/approve", reviewId).header(HttpHeaders.AUTHORIZATION, as(RoleName.ADMIN)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));

        // 6. now public: course list + summary, no private ids leaked
        mockMvc.perform(get("/api/v1/courses/{id}/reviews", JAVA))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].reviewerName").value("Leo L."))
                .andExpect(jsonPath("$.content[0].learnerId").doesNotExist())
                .andExpect(jsonPath("$.content[0].enrolmentId").doesNotExist());
        mockMvc.perform(get("/api/v1/courses/{id}/rating-summary", JAVA))
                .andExpect(jsonPath("$.reviewCount").value(1))
                .andExpect(jsonPath("$.averageRating").value(5.0))
                .andExpect(jsonPath("$.ratingCounts.5").value(1));

        // 7. M6 saved a notification for the learner after the approval committed
        assertThat(reviewNotificationsOfLearner()).hasSize(1);

        // 8. trainer: own course OK, someone else's 403
        mockMvc.perform(get("/api/v1/reviews/trainer/courses").header(HttpHeaders.AUTHORIZATION, as(RoleName.TRAINER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/v1/reviews/trainer/courses/{id}", JAVA).header(HttpHeaders.AUTHORIZATION, as(RoleName.TRAINER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.summary.reviewCount").value(1));
        mockMvc.perform(get("/api/v1/reviews/trainer/courses/{id}", OTHER).header(HttpHeaders.AUTHORIZATION, as(RoleName.TRAINER)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("NOT_COURSE_TRAINER"));

        // 9. other learner cannot edit; owner edits -> PENDING again -> hidden
        mockMvc.perform(put("/api/v1/reviews/{id}", reviewId).header(HttpHeaders.AUTHORIZATION, bearerFor(otherLearnerId, RoleName.LEARNER))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("NOT_REVIEW_OWNER"));
        mockMvc.perform(put("/api/v1/reviews/{id}", reviewId).header(HttpHeaders.AUTHORIZATION, as(RoleName.LEARNER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":2,\"comment\":\"Second look: too fast for beginners.\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING"));
        mockMvc.perform(get("/api/v1/courses/{id}/rating-summary", JAVA)).andExpect(jsonPath("$.reviewCount").value(0));

        // 10. admin rejects with a reason; learner sees it
        mockMvc.perform(patch("/api/v1/reviews/{id}/reject", reviewId).header(HttpHeaders.AUTHORIZATION, as(RoleName.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Please keep it about the course.\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"));
        mockMvc.perform(get("/api/v1/reviews/me").header(HttpHeaders.AUTHORIZATION, as(RoleName.LEARNER)))
                .andExpect(jsonPath("$[0].status").value("REJECTED"))
                .andExpect(jsonPath("$[0].rejectionReason").value("Please keep it about the course."));
        assertThat(reviewNotificationsOfLearner()).hasSize(2);

        // 11. delete (soft) then review again -> the same row is reused
        mockMvc.perform(delete("/api/v1/reviews/{id}", reviewId).header(HttpHeaders.AUTHORIZATION, as(RoleName.LEARNER)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/reviews/me").header(HttpHeaders.AUTHORIZATION, as(RoleName.LEARNER)))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(post("/api/v1/enrolments/{id}/reviews", COMPLETED_ENROLMENT)
                        .header(HttpHeaders.AUTHORIZATION, as(RoleName.LEARNER)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewId").value(reviewId))
                .andExpect(jsonPath("$.status").value("PENDING"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM monolith.review", Long.class)).isEqualTo(1L);
    }
}
