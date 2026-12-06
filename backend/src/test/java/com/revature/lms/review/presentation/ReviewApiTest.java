package com.revature.lms.review.presentation;

import com.revature.lms.identity.domain.enums.RoleName;
import com.revature.lms.review.application.dto.CourseFeedbackResponse;
import com.revature.lms.review.application.dto.ModerationStatsResponse;
import com.revature.lms.review.application.dto.PageResponse;
import com.revature.lms.review.application.dto.PublicReviewResponse;
import com.revature.lms.review.application.dto.RatingSummaryResponse;
import com.revature.lms.review.application.dto.RejectReviewRequest;
import com.revature.lms.review.application.dto.ReviewRequest;
import com.revature.lms.review.application.dto.ReviewResponse;
import com.revature.lms.review.application.dto.EligibleEnrolmentResponse;
import com.revature.lms.review.application.service.ReviewActor;
import com.revature.lms.review.application.service.ReviewModerationService;
import com.revature.lms.review.application.service.ReviewService;
import com.revature.lms.review.application.service.TrainerFeedbackService;
import com.revature.lms.review.domain.enums.ReviewStatus;
import com.revature.lms.review.exception.CourseNotFoundException;
import com.revature.lms.review.exception.DuplicateReviewException;
import com.revature.lms.review.exception.EnrollmentNotFoundException;
import com.revature.lms.review.exception.InvalidModerationException;
import com.revature.lms.review.exception.ReviewAccessDeniedException;
import com.revature.lms.review.exception.ReviewNotEligibleException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Controllers + security + error JSON. Services are mocked; tokens and the security chain are real.
 */
class ReviewApiTest extends ReviewWebTestSupport {

    private static final String GOOD_BODY = "{\"rating\":5,\"comment\":\"Clear explanations and great labs.\"}";
    private static final OffsetDateTime AT = OffsetDateTime.parse("2026-12-01T10:00:00Z");

    @MockitoBean
    private ReviewService reviewService;
    @MockitoBean
    private ReviewModerationService moderationService;
    @MockitoBean
    private TrainerFeedbackService trainerService;

    private static ReviewResponse response(ReviewStatus status) {
        return new ReviewResponse(100L, 11L, 1L, "Java Fundamentals", 7L, "Leo L.", 5,
                "Clear explanations and great labs.", status, null, AT, AT, null);
    }

    private ReviewActor learner() {
        return new ReviewActor(ids.get(RoleName.LEARNER), RoleName.LEARNER);
    }

    private ReviewActor admin() {
        return new ReviewActor(ids.get(RoleName.ADMIN), RoleName.ADMIN);
    }

    private ResultActions postReview(String auth, String body) throws Exception {
        var request = post("/api/v1/enrolments/11/reviews").contentType(MediaType.APPLICATION_JSON).content(body);
        if (auth != null) {
            request.header(HttpHeaders.AUTHORIZATION, auth);
        }
        return mockMvc.perform(request);
    }

    /** The one error format of the review module. */
    private static void assertError(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.error").isNotEmpty())
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.path").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.traceId").isNotEmpty())
                .andExpect(jsonPath("$.validationErrors").isMap())
                .andExpect(header().exists("X-Trace-Id"));
    }

    @Nested
    class Authentication {

        @Test
        void noTokenIs401WithMyErrorJson() throws Exception {
            ResultActions result = postReview(null, GOOD_BODY);

            assertError(result, 401, "UNAUTHENTICATED");
            result.andExpect(jsonPath("$.path").value("/api/v1/enrolments/11/reviews"))
                    .andExpect(jsonPath("$.error").value("Unauthorized"));
            verifyNoInteractions(reviewService);
        }

        @Test
        void tamperedOrGarbageTokenIs401() throws Exception {
            String token = bearer(RoleName.LEARNER);
            assertError(postReview(token.substring(0, token.length() - 3) + "abc", GOOD_BODY), 401, "UNAUTHENTICATED");
            assertError(postReview("Bearer not-a-jwt", GOOD_BODY), 401, "UNAUTHENTICATED");
        }

        @Test
        void tokenOfADeletedUserIs401() throws Exception {
            assertError(postReview(bearerFor(999_999L, RoleName.LEARNER), GOOD_BODY), 401, "UNAUTHENTICATED");
        }

        @Test
        void wrongRoleIs403NotA401() throws Exception {
            assertError(postReview(bearer(RoleName.TRAINER), GOOD_BODY), 403, "ACCESS_DENIED");
            assertError(postReview(bearer(RoleName.ADMIN), GOOD_BODY), 403, "ACCESS_DENIED");
            verifyNoInteractions(reviewService);
        }

        @Test
        void callerTraceIdIsEchoedAndUnsafeOnesAreReplaced() throws Exception {
            mockMvc.perform(post("/api/v1/enrolments/11/reviews").header("X-Trace-Id", "demo-trace-123")
                            .contentType(MediaType.APPLICATION_JSON).content(GOOD_BODY))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string("X-Trace-Id", "demo-trace-123"))
                    .andExpect(jsonPath("$.traceId").value("demo-trace-123"));
            mockMvc.perform(post("/api/v1/enrolments/11/reviews").header("X-Trace-Id", "<script>")
                            .contentType(MediaType.APPLICATION_JSON).content(GOOD_BODY))
                    .andExpect(jsonPath("$.traceId").value(not(containsString("<"))))
                    .andExpect(jsonPath("$.traceId").value(matchesPattern("[A-Za-z0-9-]+")));
        }

        @Test
        void otherModulesKeepTheirOwnSecurityAndErrorFormat() throws Exception {
            // M6's URL is not matched by my chain, so M1's chain answers (no "code" field)
            mockMvc.perform(get("/api/v1/notifications"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").doesNotExist());
        }
    }

    @Nested
    class LearnerEndpoints {

        @Test
        void learnerCreatesAReview201() throws Exception {
            when(reviewService.createReview(any(), eq(11L), any())).thenReturn(response(ReviewStatus.PENDING));

            postReview(bearer(RoleName.LEARNER), GOOD_BODY)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.reviewId").value(100))
                    .andExpect(jsonPath("$.enrolmentId").value(11))
                    .andExpect(jsonPath("$.status").value("PENDING"))
                    .andExpect(jsonPath("$.courseName").value("Java Fundamentals"));

            verify(reviewService).createReview(learner(), 11L, new ReviewRequest(5, "Clear explanations and great labs."));
        }

        @Test
        void invalidBodyIs400WithFieldErrors() throws Exception {
            ResultActions result = postReview(bearer(RoleName.LEARNER), "{\"rating\":9,\"comment\":\"short\"}");

            assertError(result, 400, "VALIDATION_FAILED");
            result.andExpect(jsonPath("$.validationErrors.rating").value("rating must be between 1 and 5"))
                    .andExpect(jsonPath("$.validationErrors.comment").isNotEmpty());
            verifyNoInteractions(reviewService);
        }

        @Test
        void brokenJsonIs400() throws Exception {
            assertError(postReview(bearer(RoleName.LEARNER), "{\"rating\":"), 400, "MALFORMED_REQUEST");
        }

        @Test
        void wrongContentTypeIs415() throws Exception {
            ResultActions result = mockMvc.perform(post("/api/v1/enrolments/11/reviews")
                    .header(HttpHeaders.AUTHORIZATION, bearer(RoleName.LEARNER))
                    .contentType(MediaType.TEXT_PLAIN).content("five stars"));
            assertError(result, 415, "UNSUPPORTED_MEDIA_TYPE");
        }

        @Test
        void nonNumericIdIs400() throws Exception {
            assertError(mockMvc.perform(post("/api/v1/enrolments/abc/reviews")
                            .header(HttpHeaders.AUTHORIZATION, bearer(RoleName.LEARNER))
                            .contentType(MediaType.APPLICATION_JSON).content(GOOD_BODY)),
                    400, "INVALID_PARAMETER");
        }

        @Test
        void serviceErrorsKeepTheirStatusAndCode() throws Exception {
            when(reviewService.createReview(any(), eq(11L), any()))
                    .thenThrow(new DuplicateReviewException())
                    .thenThrow(new ReviewNotEligibleException("NOT_ENROLMENT_OWNER", "You can only review your own enrolments"))
                    .thenThrow(new ReviewNotEligibleException("ENROLMENT_NOT_COMPLETED", "Finish the course first"))
                    .thenThrow(new EnrollmentNotFoundException(11L));

            assertError(postReview(bearer(RoleName.LEARNER), GOOD_BODY), 409, "DUPLICATE_REVIEW");
            assertError(postReview(bearer(RoleName.LEARNER), GOOD_BODY), 403, "NOT_ENROLMENT_OWNER");
            assertError(postReview(bearer(RoleName.LEARNER), GOOD_BODY), 403, "ENROLMENT_NOT_COMPLETED");
            assertError(postReview(bearer(RoleName.LEARNER), GOOD_BODY), 404, "ENROLMENT_NOT_FOUND");
        }

        @Test
        void unexpectedErrorIs500WithoutLeakingDetails() throws Exception {
            when(reviewService.createReview(any(), eq(11L), any())).thenThrow(new IllegalStateException("SQL secret detail"));

            ResultActions result = postReview(bearer(RoleName.LEARNER), GOOD_BODY);

            assertError(result, 500, "INTERNAL_ERROR");
            result.andExpect(jsonPath("$.message").value(not(containsString("secret"))));
        }

        @Test
        void myReviewsAndReviewableEnrolments() throws Exception {
            when(reviewService.getMyReviews(learner())).thenReturn(List.of(response(ReviewStatus.REJECTED)));
            when(reviewService.getEligibleEnrolments(learner())).thenReturn(List.of(
                    new EligibleEnrolmentResponse(11L, 1L, "Java Fundamentals", "Tara T.", "COMPLETED", AT, true, null, null)));

            mockMvc.perform(get("/api/v1/reviews/me").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.LEARNER)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].status").value("REJECTED"));
            mockMvc.perform(get("/api/v1/reviews/eligible").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.LEARNER)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].enrolmentId").value(11))
                    .andExpect(jsonPath("$[0].courseName").value("Java Fundamentals"))
                    .andExpect(jsonPath("$[0].trainerName").value("Tara T."))
                    .andExpect(jsonPath("$[0].enrolmentStatus").value("COMPLETED"))
                    .andExpect(jsonPath("$[0].canReview").value(true));
            assertError(mockMvc.perform(get("/api/v1/reviews/eligible").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.ADMIN))),
                    403, "ACCESS_DENIED");
            assertError(mockMvc.perform(get("/api/v1/reviews/eligible")), 401, "UNAUTHENTICATED");
            assertError(mockMvc.perform(get("/api/v1/reviews/me").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.TRAINER))),
                    403, "ACCESS_DENIED");
        }

        @Test
        void learnerEditsAndDeletesOwnReview() throws Exception {
            when(reviewService.updateReview(any(), eq(100L), any())).thenReturn(response(ReviewStatus.PENDING));

            mockMvc.perform(put("/api/v1/reviews/100").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.LEARNER))
                            .contentType(MediaType.APPLICATION_JSON).content(GOOD_BODY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("PENDING"));
            mockMvc.perform(delete("/api/v1/reviews/100").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.LEARNER)))
                    .andExpect(status().isNoContent());

            verify(reviewService).deleteReview(learner(), 100L);
        }

        @Test
        void editingSomeoneElsesReviewIs403() throws Exception {
            when(reviewService.updateReview(any(), eq(100L), any()))
                    .thenThrow(new ReviewAccessDeniedException("NOT_REVIEW_OWNER", "You can only change your own review"));

            assertError(mockMvc.perform(put("/api/v1/reviews/100").header(HttpHeaders.AUTHORIZATION, bearerFor(otherLearnerId, RoleName.LEARNER))
                    .contentType(MediaType.APPLICATION_JSON).content(GOOD_BODY)), 403, "NOT_REVIEW_OWNER");
        }

        @Test
        void adminMayDeleteButTrainerMayNot() throws Exception {
            mockMvc.perform(delete("/api/v1/reviews/100").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.ADMIN)))
                    .andExpect(status().isNoContent());
            verify(reviewService).deleteReview(admin(), 100L);
            assertError(mockMvc.perform(delete("/api/v1/reviews/100").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.TRAINER))),
                    403, "ACCESS_DENIED");
        }
    }

    @Nested
    class PublicEndpoints {

        @Test
        void courseReviewsNeedNoLogin() throws Exception {
            when(reviewService.getCourseReviews(1L, "highest", 2, 5)).thenReturn(new PageResponse<>(
                    List.of(new PublicReviewResponse(100L, 5, "Great", "Leo L.", AT, AT)), 2, 5, 11, 3));

            mockMvc.perform(get("/api/v1/courses/1/reviews?sort=highest&page=2&size=5"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].reviewerName").value("Leo L."))
                    .andExpect(jsonPath("$.content[0].learnerId").doesNotExist())
                    .andExpect(jsonPath("$.totalElements").value(11))
                    .andExpect(jsonPath("$.totalPages").value(3));
        }

        @Test
        void defaultsAreNewestFirstPageTen() throws Exception {
            when(reviewService.getCourseReviews(1L, null, 0, 10)).thenReturn(new PageResponse<>(List.of(), 0, 10, 0, 0));

            mockMvc.perform(get("/api/v1/courses/1/reviews").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.LEARNER)))
                    .andExpect(status().isOk());
            verify(reviewService).getCourseReviews(1L, null, 0, 10);
        }

        @Test
        void ratingSummaryNeedsNoLogin() throws Exception {
            when(reviewService.getRatingSummary(1L)).thenReturn(new RatingSummaryResponse(1L, "Java Fundamentals", 4.7, 3,
                    Map.of(5, 2L, 4, 1L, 3, 0L, 2, 0L, 1, 0L)));

            mockMvc.perform(get("/api/v1/courses/1/rating-summary"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.averageRating").value(4.7))
                    .andExpect(jsonPath("$.reviewCount").value(3))
                    .andExpect(jsonPath("$.ratingCounts.5").value(2));
        }

        @Test
        void unknownCourseIs404() throws Exception {
            when(reviewService.getRatingSummary(99L)).thenThrow(new CourseNotFoundException(99L));

            assertError(mockMvc.perform(get("/api/v1/courses/99/rating-summary")), 404, "COURSE_NOT_FOUND");
        }
    }

    @Nested
    class ModerationEndpoints {

        @Test
        void adminSeesTheQueueAndStats() throws Exception {
            when(moderationService.getQueue(admin(), "PENDING", 0, 20))
                    .thenReturn(new PageResponse<>(List.of(response(ReviewStatus.PENDING)), 0, 20, 1, 1));
            when(moderationService.getStats(admin())).thenReturn(new ModerationStatsResponse(1, 2, 3, 6));

            mockMvc.perform(get("/api/v1/reviews/moderation?status=PENDING").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.ADMIN)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].reviewerName").value("Leo L."));
            mockMvc.perform(get("/api/v1/reviews/moderation/stats").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.ADMIN)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.total").value(6));
        }

        @Test
        void nonAdminsAreForbiddenAndAnonymousUnauthenticated() throws Exception {
            assertError(mockMvc.perform(get("/api/v1/reviews/moderation").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.LEARNER))),
                    403, "ACCESS_DENIED");
            assertError(mockMvc.perform(patch("/api/v1/reviews/100/approve").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.TRAINER))),
                    403, "ACCESS_DENIED");
            assertError(mockMvc.perform(patch("/api/v1/reviews/100/approve")), 401, "UNAUTHENTICATED");
            verifyNoInteractions(moderationService);
        }

        @Test
        void approveAndReject() throws Exception {
            when(moderationService.approve(admin(), 100L)).thenReturn(response(ReviewStatus.APPROVED));
            when(moderationService.reject(admin(), 101L, new RejectReviewRequest("Please remove the phone number.")))
                    .thenReturn(response(ReviewStatus.REJECTED));

            mockMvc.perform(patch("/api/v1/reviews/100/approve").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.ADMIN)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("APPROVED"));
            mockMvc.perform(patch("/api/v1/reviews/101/reject").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.ADMIN))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Please remove the phone number.\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("REJECTED"));
        }

        @Test
        void rejectWithoutReasonIs400AndRepeatedDecisionIs409() throws Exception {
            when(moderationService.approve(admin(), 100L)).thenThrow(new InvalidModerationException("Review 100 is already approved"));

            ResultActions noReason = mockMvc.perform(patch("/api/v1/reviews/100/reject").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.ADMIN))
                    .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"  \"}"));
            assertError(noReason, 400, "VALIDATION_FAILED");
            noReason.andExpect(jsonPath("$.validationErrors.reason").isNotEmpty());
            assertError(mockMvc.perform(patch("/api/v1/reviews/100/approve").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.ADMIN))),
                    409, "INVALID_STATUS_TRANSITION");
        }
    }

    @Nested
    class TrainerEndpoints {

        @Test
        void trainerSeesOwnCourses() throws Exception {
            ReviewActor trainer = new ReviewActor(ids.get(RoleName.TRAINER), RoleName.TRAINER);
            RatingSummaryResponse summary = new RatingSummaryResponse(1L, "Java Fundamentals", 4.5, 2,
                    Map.of(5, 1L, 4, 1L, 3, 0L, 2, 0L, 1, 0L));
            when(trainerService.getMyCourses(trainer)).thenReturn(List.of(summary));
            when(trainerService.getCourseFeedback(trainer, 1L, "lowest", 0, 10))
                    .thenReturn(new CourseFeedbackResponse(summary, new PageResponse<>(List.of(), 0, 10, 0, 0)));

            mockMvc.perform(get("/api/v1/reviews/trainer/courses").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.TRAINER)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].courseName").value("Java Fundamentals"));
            mockMvc.perform(get("/api/v1/reviews/trainer/courses/1?sort=lowest").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.TRAINER)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.summary.averageRating").value(4.5))
                    .andExpect(jsonPath("$.reviews.totalElements").value(0));
        }

        @Test
        void otherTrainersCourseIs403AndLearnersAreForbidden() throws Exception {
            when(trainerService.getCourseFeedback(any(), eq(3L), any(), anyInt(), anyInt()))
                    .thenThrow(new ReviewAccessDeniedException("NOT_COURSE_TRAINER", "You can only see feedback for your own courses"));

            assertError(mockMvc.perform(get("/api/v1/reviews/trainer/courses/3").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.TRAINER))),
                    403, "NOT_COURSE_TRAINER");
            assertError(mockMvc.perform(get("/api/v1/reviews/trainer/courses").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.LEARNER))),
                    403, "ACCESS_DENIED");
        }

        @Test
        void serviceLevelRoleCheckIsAlsoMappedTo403() throws Exception {
            doThrow(new ReviewAccessDeniedException("ROLE_NOT_ALLOWED", "Only trainers and admins"))
                    .when(trainerService).getMyCourses(any());

            assertError(mockMvc.perform(get("/api/v1/reviews/trainer/courses").header(HttpHeaders.AUTHORIZATION, bearer(RoleName.ADMIN))),
                    403, "ROLE_NOT_ALLOWED");
        }
    }
}
