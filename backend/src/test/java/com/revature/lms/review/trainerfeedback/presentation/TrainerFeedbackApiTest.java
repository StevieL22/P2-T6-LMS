package com.revature.lms.review.trainerfeedback.presentation;

import com.revature.lms.identity.domain.enums.RoleName;
import com.revature.lms.review.application.service.ReviewActor;
import com.revature.lms.review.exception.CourseNotFoundException;
import com.revature.lms.review.exception.ReviewAccessDeniedException;
import com.revature.lms.review.presentation.ReviewWebTestSupport;
import com.revature.lms.review.trainerfeedback.application.dto.AdminFeedbackAnswerResponse;
import com.revature.lms.review.trainerfeedback.application.dto.AdminFeedbackRequestResponse;
import com.revature.lms.review.trainerfeedback.application.dto.CategoryAverages;
import com.revature.lms.review.trainerfeedback.application.dto.FeedbackRequestCreateRequest;
import com.revature.lms.review.trainerfeedback.application.dto.FeedbackSubmissionRequest;
import com.revature.lms.review.trainerfeedback.application.dto.FeedbackThanksResponse;
import com.revature.lms.review.trainerfeedback.application.dto.LearnerFeedbackRequestResponse;
import com.revature.lms.review.trainerfeedback.application.dto.TeachingFeedbackResponse;
import com.revature.lms.review.trainerfeedback.application.dto.TrainerFeedbackCourseResponse;
import com.revature.lms.review.trainerfeedback.application.dto.TrainerInsightDetailResponse;
import com.revature.lms.review.trainerfeedback.application.dto.TrainerInsightResponse;
import com.revature.lms.review.trainerfeedback.application.service.FeedbackAnswerService;
import com.revature.lms.review.trainerfeedback.application.service.FeedbackRequestService;
import com.revature.lms.review.trainerfeedback.application.service.TrainerInsightsService;
import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackRequestStatus;
import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackTrend;
import com.revature.lms.review.trainerfeedback.exception.DuplicateFeedbackException;
import com.revature.lms.review.trainerfeedback.exception.FeedbackRequestAlreadyOpenException;
import com.revature.lms.review.trainerfeedback.exception.FeedbackRequestClosedException;
import com.revature.lms.review.trainerfeedback.exception.FeedbackRequestNotFoundException;
import com.revature.lms.review.trainerfeedback.exception.TrainerNotFoundException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Trainer feedback HTTP API with M1's REAL JWT security (tokens signed by JwtService, role read from the DB)
 * and mocked services: 401 vs 403 per role area, request/response JSON, error JSON (code + traceId).
 */
class TrainerFeedbackApiTest extends ReviewWebTestSupport {

    private static final String BASE = "/api/v1/trainer-feedback";
    private static final OffsetDateTime T = OffsetDateTime.parse("2026-12-04T12:00:00Z");
    private static final CategoryAverages AVG = new CategoryAverages(4.3, 4.0, 3.7, 4.5, 4.0);

    @MockitoBean
    private FeedbackRequestService trainerSide;
    @MockitoBean
    private FeedbackAnswerService learnerSide;
    @MockitoBean
    private TrainerInsightsService adminSide;

    private ReviewActor actor(RoleName role) {
        return new ReviewActor(ids.get(role), role);
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, RoleName role) {
        return request.header(HttpHeaders.AUTHORIZATION, bearer(role));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static TeachingFeedbackResponse results(boolean available) {
        return new TeachingFeedbackResponse(300L, 1L, "Java Fundamentals", FeedbackRequestStatus.OPEN, "Week 1", T, null, null,
                available ? 4 : 2, 3, available, available ? AVG : null, available ? List.of("Clear", "Fast") : List.of());
    }

    @Nested
    class Security {

        @Test
        void everyAreaNeedsAToken() throws Exception {
            for (var request : List.of(get(BASE + "/trainer/courses"), get(BASE + "/trainer/requests"),
                    post(BASE + "/trainer/requests"), post(BASE + "/trainer/requests/1/close"),
                    get(BASE + "/trainer/requests/1/results"), get(BASE + "/learner/requests"),
                    post(BASE + "/learner/requests/1/responses"), get(BASE + "/admin/insights"),
                    get(BASE + "/admin/trainers/5"))) {
                mockMvc.perform(request)
                        .andExpect(status().isUnauthorized())
                        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                        .andExpect(jsonPath("$.traceId").isNotEmpty());
            }
            verifyNoInteractions(trainerSide, learnerSide, adminSide);
        }

        @Test
        void aBadTokenIs401() throws Exception {
            mockMvc.perform(get(BASE + "/learner/requests").header(HttpHeaders.AUTHORIZATION, "Bearer not.a.jwt"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void eachAreaIsOnlyForItsRole() throws Exception {
            for (RoleName role : List.of(RoleName.LEARNER, RoleName.ADMIN)) {
                mockMvc.perform(as(get(BASE + "/trainer/requests"), role))
                        .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
                mockMvc.perform(as(get(BASE + "/trainer/requests/300/results"), role)).andExpect(status().isForbidden());
            }
            for (RoleName role : List.of(RoleName.TRAINER, RoleName.ADMIN)) {
                mockMvc.perform(as(get(BASE + "/learner/requests"), role)).andExpect(status().isForbidden());
                mockMvc.perform(as(json(post(BASE + "/learner/requests/300/responses"), "{\"overall\":5}"), role))
                        .andExpect(status().isForbidden());
            }
            for (RoleName role : List.of(RoleName.TRAINER, RoleName.LEARNER)) {
                mockMvc.perform(as(get(BASE + "/admin/insights"), role))
                        .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
                mockMvc.perform(as(get(BASE + "/admin/trainers/5"), role)).andExpect(status().isForbidden());
            }
            verifyNoInteractions(trainerSide, learnerSide, adminSide);
        }
    }

    @Nested
    class TrainerSide {

        @Test
        void myCourses() throws Exception {
            when(trainerSide.getMyCourses(actor(RoleName.TRAINER))).thenReturn(List.of(
                    new TrainerFeedbackCourseResponse(1L, "Java Fundamentals", 300L, null)));

            mockMvc.perform(as(get(BASE + "/trainer/courses"), RoleName.TRAINER))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].courseName").value("Java Fundamentals"))
                    .andExpect(jsonPath("$[0].openRequestId").value(300));
        }

        @Test
        void requestFeedbackReturns201() throws Exception {
            when(trainerSide.create(eq(actor(RoleName.TRAINER)), any(FeedbackRequestCreateRequest.class))).thenReturn(results(false));

            mockMvc.perform(as(json(post(BASE + "/trainer/requests"),
                            "{\"courseId\":1,\"message\":\"Week 1\",\"closesAt\":\"2026-12-20T17:00:00Z\"}"), RoleName.TRAINER))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.requestId").value(300))
                    .andExpect(jsonPath("$.status").value("OPEN"))
                    .andExpect(jsonPath("$.minimumResponses").value(3));
            verify(trainerSide).create(actor(RoleName.TRAINER),
                    new FeedbackRequestCreateRequest(1L, "Week 1", OffsetDateTime.parse("2026-12-20T17:00:00Z")));
        }

        @Test
        void requestBodyIsValidated() throws Exception {
            mockMvc.perform(as(json(post(BASE + "/trainer/requests"), "{\"message\":\"" + "x".repeat(501) + "\"}"), RoleName.TRAINER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.validationErrors.courseId").exists())
                    .andExpect(jsonPath("$.validationErrors.message").value("Message must be 500 characters or fewer"));
            mockMvc.perform(as(json(post(BASE + "/trainer/requests"), "{not json"), RoleName.TRAINER))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
            verifyNoInteractions(trainerSide);
        }

        @Test
        void serviceErrorsBecomeTheReviewErrorJson() throws Exception {
            when(trainerSide.create(eq(actor(RoleName.TRAINER)), any())).thenThrow(new FeedbackRequestAlreadyOpenException());
            mockMvc.perform(as(json(post(BASE + "/trainer/requests"), "{\"courseId\":1}"), RoleName.TRAINER))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("FEEDBACK_REQUEST_ALREADY_OPEN"))
                    .andExpect(jsonPath("$.path").value(BASE + "/trainer/requests"))
                    .andExpect(jsonPath("$.traceId").isNotEmpty());

            when(trainerSide.close(actor(RoleName.TRAINER), 300L)).thenThrow(new FeedbackRequestClosedException());
            mockMvc.perform(as(post(BASE + "/trainer/requests/300/close"), RoleName.TRAINER))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FEEDBACK_REQUEST_CLOSED"));

            when(trainerSide.getResults(actor(RoleName.TRAINER), 301L))
                    .thenThrow(new ReviewAccessDeniedException("NOT_REQUEST_OWNER", "You can only see your own feedback requests"));
            mockMvc.perform(as(get(BASE + "/trainer/requests/301/results"), RoleName.TRAINER))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("NOT_REQUEST_OWNER"));

            when(trainerSide.getResults(actor(RoleName.TRAINER), 999L)).thenThrow(new FeedbackRequestNotFoundException(999L));
            mockMvc.perform(as(get(BASE + "/trainer/requests/999/results"), RoleName.TRAINER))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("FEEDBACK_REQUEST_NOT_FOUND"));

            when(trainerSide.create(eq(actor(RoleName.TRAINER)), eq(new FeedbackRequestCreateRequest(99L, null, null))))
                    .thenThrow(new CourseNotFoundException(99L));
            mockMvc.perform(as(json(post(BASE + "/trainer/requests"), "{\"courseId\":99}"), RoleName.TRAINER))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"));

            mockMvc.perform(as(get(BASE + "/trainer/requests/abc/results"), RoleName.TRAINER))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
        }

        @Test
        void resultsAndListAreAnonymous() throws Exception {
            when(trainerSide.getResults(actor(RoleName.TRAINER), 300L)).thenReturn(results(true));
            when(trainerSide.getMyRequests(actor(RoleName.TRAINER))).thenReturn(List.of(results(true), results(false)));
            when(trainerSide.close(actor(RoleName.TRAINER), 300L)).thenReturn(results(true));

            mockMvc.perform(as(get(BASE + "/trainer/requests/300/results"), RoleName.TRAINER))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.averages.overall").value(4.3))
                    .andExpect(jsonPath("$.comments[0]").value("Clear"))
                    .andExpect(content().string(not(containsString("learner"))))
                    .andExpect(content().string(not(containsString("email"))));
            mockMvc.perform(as(get(BASE + "/trainer/requests"), RoleName.TRAINER))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[1].resultsAvailable").value(false))
                    .andExpect(jsonPath("$[1].averages").doesNotExist());
            mockMvc.perform(as(post(BASE + "/trainer/requests/300/close"), RoleName.TRAINER)).andExpect(status().isOk());
        }
    }

    @Nested
    class LearnerSide {

        @Test
        void listOpenRequests() throws Exception {
            when(learnerSide.getMyOpenRequests(actor(RoleName.LEARNER))).thenReturn(List.of(
                    new LearnerFeedbackRequestResponse(300L, 1L, "Java Fundamentals", "Tara T.", "Week 1", null, false)));

            mockMvc.perform(as(get(BASE + "/learner/requests"), RoleName.LEARNER))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].trainerName").value("Tara T."))
                    .andExpect(jsonPath("$[0].answered").value(false));
        }

        @Test
        void answerReturns201WithTheThankYou() throws Exception {
            FeedbackSubmissionRequest body = new FeedbackSubmissionRequest(5, 4, null, null, 3, "Great");
            when(learnerSide.submit(actor(RoleName.LEARNER), 300L, body))
                    .thenReturn(new FeedbackThanksResponse(300L, "Java Fundamentals", "Thanks, your feedback is anonymous to your trainer."));

            mockMvc.perform(as(json(post(BASE + "/learner/requests/300/responses"),
                            "{\"overall\":5,\"clarity\":4,\"engagement\":3,\"comment\":\"Great\"}"), RoleName.LEARNER))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.message").value("Thanks, your feedback is anonymous to your trainer."));
        }

        @Test
        void answerIsValidated() throws Exception {
            mockMvc.perform(as(json(post(BASE + "/learner/requests/300/responses"),
                            "{\"clarity\":6,\"comment\":\"" + "x".repeat(1001) + "\"}"), RoleName.LEARNER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.validationErrors.overall").value("Overall rating is required"))
                    .andExpect(jsonPath("$.validationErrors.clarity").value("Ratings are 1 to 5"))
                    .andExpect(jsonPath("$.validationErrors.comment").exists());
            verifyNoInteractions(learnerSide);
        }

        @Test
        void notEnrolledDuplicateAndClosedAreReported() throws Exception {
            String body = "{\"overall\":4}";
            FeedbackSubmissionRequest parsed = new FeedbackSubmissionRequest(4, null, null, null, null, null);
            when(learnerSide.submit(actor(RoleName.LEARNER), 301L, parsed))
                    .thenThrow(new ReviewAccessDeniedException("NOT_ENROLLED_IN_COURSE", "Only learners of this course can answer"));
            when(learnerSide.submit(actor(RoleName.LEARNER), 302L, parsed)).thenThrow(new DuplicateFeedbackException());
            when(learnerSide.submit(actor(RoleName.LEARNER), 303L, parsed)).thenThrow(new FeedbackRequestClosedException());

            mockMvc.perform(as(json(post(BASE + "/learner/requests/301/responses"), body), RoleName.LEARNER))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("NOT_ENROLLED_IN_COURSE"));
            mockMvc.perform(as(json(post(BASE + "/learner/requests/302/responses"), body), RoleName.LEARNER))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_FEEDBACK"));
            mockMvc.perform(as(json(post(BASE + "/learner/requests/303/responses"), body), RoleName.LEARNER))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FEEDBACK_REQUEST_CLOSED"));
        }

        @Test
        void learnersCannotReadResultsOrInsights() throws Exception {
            mockMvc.perform(as(get(BASE + "/trainer/requests/300/results"), RoleName.LEARNER))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value("Your role is not allowed to do this."));
            mockMvc.perform(as(get(BASE + "/admin/insights"), RoleName.LEARNER)).andExpect(status().isForbidden());
        }
    }

    @Nested
    class AdminSide {

        private final TrainerInsightResponse omar = new TrainerInsightResponse(6L, "Omar Owens", 1, 1, 3,
                new CategoryAverages(2.7, 2.3, 2.3, 2.7, 2.7), T, FeedbackTrend.NONE, null, true);

        @Test
        void insightsWithFilters() throws Exception {
            when(adminSide.getInsights(actor(RoleName.ADMIN), 3L, LocalDate.parse("2026-11-01"), LocalDate.parse("2026-12-31"), true))
                    .thenReturn(List.of(omar));

            mockMvc.perform(as(get(BASE + "/admin/insights?courseId=3&from=2026-11-01&to=2026-12-31&flaggedOnly=true"), RoleName.ADMIN))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].trainerName").value("Omar Owens"))
                    .andExpect(jsonPath("$[0].needsAttention").value(true))
                    .andExpect(jsonPath("$[0].averages.overall").value(2.7))
                    .andExpect(jsonPath("$[0].trend").value("NONE"));
        }

        @Test
        void insightsWithoutFiltersAndABadDateIs400() throws Exception {
            when(adminSide.getInsights(eq(actor(RoleName.ADMIN)), isNull(), isNull(), isNull(), eq(false))).thenReturn(List.of());
            mockMvc.perform(as(get(BASE + "/admin/insights"), RoleName.ADMIN)).andExpect(status().isOk());

            mockMvc.perform(as(get(BASE + "/admin/insights?from=yesterday"), RoleName.ADMIN))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
        }

        @Test
        void trainerDetailShowsWhoWroteEachAnswer() throws Exception {
            AdminFeedbackAnswerResponse answer = new AdminFeedbackAnswerResponse(1L, 7L, "Leo Learner", "leo@lms.test",
                    2, 2, 3, 3, 2, "Too fast", T);
            AdminFeedbackRequestResponse request = new AdminFeedbackRequestResponse(402L, 3L, "React Basics",
                    FeedbackRequestStatus.CLOSED, null, T, null, T, T, 1, omar.averages(), List.of(answer));
            when(adminSide.getTrainerDetail(actor(RoleName.ADMIN), 6L, null, null, null))
                    .thenReturn(new TrainerInsightDetailResponse(omar, List.of(request)));
            when(adminSide.getTrainerDetail(actor(RoleName.ADMIN), 99L, null, null, null)).thenThrow(new TrainerNotFoundException(99L));

            mockMvc.perform(as(get(BASE + "/admin/trainers/6"), RoleName.ADMIN))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.trainer.trainerName").value("Omar Owens"))
                    .andExpect(jsonPath("$.requests[0].responses[0].learnerName").value("Leo Learner"))
                    .andExpect(jsonPath("$.requests[0].responses[0].learnerEmail").value("leo@lms.test"));
            mockMvc.perform(as(get(BASE + "/admin/trainers/99"), RoleName.ADMIN))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("TRAINER_NOT_FOUND"));
        }
    }
}
