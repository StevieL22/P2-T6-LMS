package com.revature.lms.assessment.integration;

import com.revature.lms.assessment.domain.enums.UserRole;
import com.revature.lms.assessment.presentation.WebTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Security end to end: 401 vs 403, ownership, enrolment, and what a learner's JSON must never contain. */
class AssessmentSecurityIntegrationTest extends IntegrationTestSupport {

    // ------------------------------------------------------------------ 401: who are you?

    @Test
    void noTokenIs401WithTheErrorJson() throws Exception {
        mockMvc.perform(get("/api/v1/courses/{courseId}/assessments", COURSE))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.path").value("/api/v1/courses/1/assessments"));
    }

    @Test
    void aTokenSignedWithAnotherKeyIs401() throws Exception {
        String forged = WebTestSupport.mintToken(
                "b3RoZXItc2VjcmV0LW90aGVyLXNlY3JldC1vdGhlci1zZWNyZXQtb3RoZXItMTIz", claims -> { });

        mockMvc.perform(get("/api/v1/courses/{courseId}/assessments", COURSE)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + forged))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void anExpiredTokenIs401() throws Exception {
        String expired = WebTestSupport.mintToken(WebTestSupport.SECRET_BASE64, claims -> claims
                .issuedAt(Instant.now().minusSeconds(3600)).expiresAt(Instant.now().minusSeconds(1800)));

        mockMvc.perform(get("/api/v1/courses/{courseId}/assessments", COURSE)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------ 403: you may not

    @Test
    void aLearnerCannotCreateOrManageQuizzes() throws Exception {
        long quizId = createPublishedQuiz(1L, null, null);

        call(post("/api/v1/courses/{courseId}/assessments", COURSE), LEARNER, UserRole.LEARNER,
                quizJson("Mine", 1L, null, null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        call(patch("/api/v1/assessments/{id}/close", quizId), LEARNER, UserRole.LEARNER)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        getAs("/api/v1/assessments/{id}/attempts", LEARNER, UserRole.LEARNER, quizId)
                .andExpect(status().isForbidden());
    }

    @Test
    void anotherCoursesTrainerCannotSeeOrManageTheQuiz() throws Exception {
        long quizId = createPublishedQuiz(1L, null, null);

        getAs("/api/v1/assessments/{id}", OTHER_TRAINER, UserRole.TRAINER, quizId)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_COURSE_OWNER"));
        call(patch("/api/v1/assessments/{id}/close", quizId), OTHER_TRAINER, UserRole.TRAINER)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_COURSE_OWNER"));
        call(post("/api/v1/courses/{courseId}/assessments", COURSE), OTHER_TRAINER, UserRole.TRAINER,
                quizJson("Not my course", 1L, null, null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_COURSE_OWNER"));
        getAs("/api/v1/assessments/{id}/attempts", OTHER_TRAINER, UserRole.TRAINER, quizId)
                .andExpect(status().isForbidden());
    }

    @Test
    void anAdminCanManageAnyCourse() throws Exception {
        call(post("/api/v1/courses/{courseId}/assessments", OTHER_COURSE), ADMIN, UserRole.ADMIN,
                quizJson("Admin quiz", 1L, null, null))
                .andExpect(status().isCreated());
    }

    @Test
    void trainersCannotTakeQuizzes() throws Exception {
        long quizId = createPublishedQuiz(1L, null, null);

        call(post("/api/v1/assessments/{id}/attempts", quizId), TRAINER, UserRole.TRAINER)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void aLearnerWhoIsNotEnrolledIsBlocked() throws Exception {
        long quizId = createPublishedQuiz(1L, null, null);

        for (long learner : new long[] {NOT_ENROLLED, DROPPED}) {
            getAs("/api/v1/courses/{courseId}/assessments", learner, UserRole.LEARNER, COURSE)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("NOT_ENROLLED"));
            getAs("/api/v1/assessments/{id}", learner, UserRole.LEARNER, quizId)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("NOT_ENROLLED"));
            start(quizId, learner)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("NOT_ENROLLED"));
        }
    }

    @Test
    void aLearnerCannotReadOrSubmitSomeoneElsesAttempt() throws Exception {
        long quizId = createPublishedQuiz(1L, null, null);
        ResultActions started = start(quizId, LEARNER);
        long attemptId = readLong(started, "$.attemptId");

        getAs("/api/v1/attempts/{id}", OTHER_LEARNER, UserRole.LEARNER, attemptId)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_ATTEMPT_OWNER"));
        submit(attemptId, OTHER_LEARNER, answersByText(started, "int", "True"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_ATTEMPT_OWNER"));
        getAs("/api/v1/attempts/{id}", OTHER_TRAINER, UserRole.TRAINER, attemptId)
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ never leak the answers

    @Test
    void learnersNeverReceiveTheCorrectAnswers() throws Exception {
        long quizId = createPublishedQuiz(1L, null, null);

        String quiz = body(getAs("/api/v1/assessments/{id}", LEARNER, UserRole.LEARNER, quizId)
                .andExpect(status().isOk()));
        ResultActions started = start(quizId, LEARNER).andExpect(status().isCreated());
        String result = body(submit(readLong(started, "$.attemptId"), LEARNER, answersByText(started, "String", "True")));
        String history = body(getAs("/api/v1/assessments/{id}/attempts/me", LEARNER, UserRole.LEARNER, quizId));

        // No "correct" flag on any option, anywhere a learner looks.
        assertThat(quiz).doesNotContain("\"correct\"");
        assertThat(body(started)).doesNotContain("\"correct\"");
        // The result says MY answer was wrong, but there is no field naming the right option.
        assertThat(result).contains("\"correct\":false").doesNotContain("correctOption");
        assertThat(history).doesNotContain("correctOption");
    }
}
