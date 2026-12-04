package com.revature.lms.assessment.integration;

import com.revature.lms.assessment.domain.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * FR-M5 end to end, through HTTP with real tokens: the trainer builds and publishes a quiz, an enrolled
 * learner finds it, takes it twice (fail, then pass), sees their history, and the trainer sees the attempts.
 */
class AssessmentFlowIntegrationTest extends IntegrationTestSupport {

    @Test
    void trainerCreatesAndPublishes_learnerTakesIt_bothSeeTheResults() throws Exception {
        // 1. Trainer creates the quiz: it starts as a DRAFT, and the trainer sees the correct answers.
        ResultActions created = call(post("/api/v1/courses/{courseId}/assessments", COURSE), TRAINER, UserRole.TRAINER,
                quizJson("Java Basics", 3L, 15L, null))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, containsString("/api/v1/assessments/")))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.totalPoints").value(3))
                .andExpect(jsonPath("$.questions[0].options[0].correct").value(true));
        long quizId = readLong(created, "$.id");

        // 2. Learners can't see a draft yet.
        getAs("/api/v1/courses/{courseId}/assessments", LEARNER, UserRole.LEARNER, COURSE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // 3. Publish.
        lifecycle(quizId, "publish")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.publishedAt").exists());

        // 4. The enrolled learner now lists it - accepting attempts.
        getAs("/api/v1/courses/{courseId}/assessments", LEARNER, UserRole.LEARNER, COURSE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(quizId))
                .andExpect(jsonPath("$[0].acceptingAttempts").value(true));

        // 5. Attempt 1: the server sets the deadline (start + 15 min). Wrong 2-point answer -> 1/3 = 33% -> FAIL.
        ResultActions first = start(quizId, LEARNER)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.attemptNumber").value(1))
                .andExpect(jsonPath("$.resumed").value(false))
                .andExpect(jsonPath("$.deadlineAt").value(containsString("2026-12-04T10:15")));
        long attempt1 = readLong(first, "$.attemptId");
        submit(attempt1, LEARNER, answersByText(first, "String", "True"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.earnedPoints").value(1))
                .andExpect(jsonPath("$.totalPoints").value(3))
                .andExpect(jsonPath("$.score").value(33))
                .andExpect(jsonPath("$.passed").value(false))
                .andExpect(jsonPath("$.answers[0].correct").value(false))
                .andExpect(jsonPath("$.answers[1].correct").value(true));

        // 6. Attempt 2: all right -> 100%, PASS.
        CLOCK.advance(java.time.Duration.ofMinutes(5));
        ResultActions second = start(quizId, LEARNER).andExpect(status().isCreated())
                .andExpect(jsonPath("$.attemptNumber").value(2));
        long attempt2 = readLong(second, "$.attemptId");
        submit(attempt2, LEARNER, answersByText(second, "int", "True"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(100))
                .andExpect(jsonPath("$.passed").value(true));

        // 7. The learner's history: both attempts, oldest first.
        getAs("/api/v1/assessments/{id}/attempts/me", LEARNER, UserRole.LEARNER, quizId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].attemptId").value(attempt1))
                .andExpect(jsonPath("$[0].passed").value(false))
                .andExpect(jsonPath("$[1].attemptId").value(attempt2))
                .andExpect(jsonPath("$[1].passed").value(true));

        // 8. One attempt, read back by its owner.
        getAs("/api/v1/attempts/{id}", LEARNER, UserRole.LEARNER, attempt2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(100));

        // 9. The trainer sees every attempt (paged), and can open one.
        getAs("/api/v1/assessments/{id}/attempts?page=0&size=20", TRAINER, UserRole.TRAINER, quizId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[*].userId").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is((int) LEARNER))));
        getAs("/api/v1/attempts/{id}", TRAINER, UserRole.TRAINER, attempt1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(LEARNER));
    }

    @Test
    void scoresAreRoundedDownAndThePassMarkIsInclusive() throws Exception {
        // 2 of 3 points = 66.67% -> shown as 66 -> passes a 60% mark.
        long quizId = createPublishedQuiz(1L, null, null);
        ResultActions started = start(quizId, LEARNER).andExpect(status().isCreated());

        submit(readLong(started, "$.attemptId"), LEARNER, answersByText(started, "int", "False"))
                .andExpect(jsonPath("$.earnedPoints").value(2))
                .andExpect(jsonPath("$.score").value(66))
                .andExpect(jsonPath("$.passed").value(true));
    }

    @Test
    void unansweredQuestionsScoreZero() throws Exception {
        long quizId = createPublishedQuiz(1L, null, null);
        long attemptId = readLong(start(quizId, LEARNER), "$.attemptId");

        submit(attemptId, LEARNER, "[]")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(0))
                .andExpect(jsonPath("$.passed").value(false));
    }

    @Test
    void theTrainerCanEditADraftAndChangeSettingsAfterPublishing() throws Exception {
        long quizId = createQuiz(quizJson("Draft v1", 1L, null, null));

        putAs("/api/v1/assessments/{id}", TRAINER, UserRole.TRAINER, quizJson("Draft v2", 2L, 10L, null), quizId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Draft v2"))
                .andExpect(jsonPath("$.questions.length()").value(2));

        lifecycle(quizId, "publish").andExpect(status().isOk());
        call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(
                        "/api/v1/assessments/{id}/settings", quizId), TRAINER, UserRole.TRAINER,
                "{\"maxAttempts\": 5, \"timeLimitMinutes\": null, \"dueAt\": null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxAttempts").value(5))
                .andExpect(jsonPath("$.timeLimitMinutes").doesNotExist());

        // Questions are frozen once published.
        putAs("/api/v1/assessments/{id}", TRAINER, UserRole.TRAINER, quizJson("Too late", 2L, null, null), quizId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ASSESSMENT_NOT_EDITABLE"));
    }
}
