package com.revature.lms.assessment.integration;

import com.revature.lms.assessment.domain.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The business rules end to end: attempts, time limits, due dates, the quiz lifecycle and soft delete. */
class AssessmentRulesIntegrationTest extends IntegrationTestSupport {

    // ------------------------------------------------------------------ attempts

    @Test
    void afterTheLastAllowedAttemptTheNextStartIs409() throws Exception {
        long quizId = createPublishedQuiz(2L, null, null);
        for (int i = 0; i < 2; i++) {
            ResultActions started = start(quizId, LEARNER).andExpect(status().isCreated());
            submit(readLong(started, "$.attemptId"), LEARNER, "[]").andExpect(status().isOk());
        }

        start(quizId, LEARNER)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MAX_ATTEMPTS_REACHED"));
        // Another learner still has their own attempts.
        start(quizId, OTHER_LEARNER).andExpect(status().isCreated());
    }

    @Test
    void onlyOneAttemptInProgress_startingAgainResumesTheSameAttempt() throws Exception {
        long quizId = createPublishedQuiz(3L, 30L, null);
        long attemptId = readLong(start(quizId, LEARNER).andExpect(status().isCreated()), "$.attemptId");

        CLOCK.advance(Duration.ofMinutes(10));
        start(quizId, LEARNER)
                .andExpect(status().isOk())                       // 200, not 201: nothing new was created
                .andExpect(jsonPath("$.attemptId").value(attemptId))
                .andExpect(jsonPath("$.resumed").value(true))
                .andExpect(jsonPath("$.attemptNumber").value(1))
                .andExpect(jsonPath("$.deadlineAt").value(org.hamcrest.Matchers.startsWith("2026-12-04T10:30")));

        getAs("/api/v1/assessments/{id}/attempts/me", LEARNER, UserRole.LEARNER, quizId)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("IN_PROGRESS"));
    }

    @Test
    void submittingAfterTheDeadlineIs409AndTheAttemptStaysExpired() throws Exception {
        long quizId = createPublishedQuiz(3L, 5L, null);
        ResultActions started = start(quizId, LEARNER);
        long attemptId = readLong(started, "$.attemptId");

        CLOCK.advance(Duration.ofMinutes(5).plusSeconds(31));   // past the deadline AND the 30 s grace
        submit(attemptId, LEARNER, answersByText(started, "int", "True"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ATTEMPT_TIME_EXPIRED"));

        // The EXPIRED status survived the error (it was not rolled back) and counts as used.
        getAs("/api/v1/attempts/{id}", LEARNER, UserRole.LEARNER, attemptId)
                .andExpect(jsonPath("$.status").value("EXPIRED"))
                .andExpect(jsonPath("$.score").doesNotExist());
        start(quizId, LEARNER)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.attemptNumber").value(2));
    }

    @Test
    void submittingWithinTheGracePeriodIsAccepted() throws Exception {
        long quizId = createPublishedQuiz(1L, 5L, null);
        ResultActions started = start(quizId, LEARNER);

        CLOCK.advance(Duration.ofMinutes(5).plusSeconds(20));
        submit(readLong(started, "$.attemptId"), LEARNER, answersByText(started, "int", "True"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
    }

    @Test
    void anOpenAttemptPastItsDeadlineIsExpiredWhenTheLearnerStartsAgain() throws Exception {
        long quizId = createPublishedQuiz(2L, 5L, null);
        long first = readLong(start(quizId, LEARNER), "$.attemptId");

        CLOCK.advance(Duration.ofMinutes(10));
        start(quizId, LEARNER)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.attemptNumber").value(2));
        getAs("/api/v1/attempts/{id}", LEARNER, UserRole.LEARNER, first)
                .andExpect(jsonPath("$.status").value("EXPIRED"));
    }

    @Test
    void submittingTwiceIs409() throws Exception {
        long quizId = createPublishedQuiz(1L, null, null);
        long attemptId = readLong(start(quizId, LEARNER), "$.attemptId");
        submit(attemptId, LEARNER, "[]").andExpect(status().isOk());

        submit(attemptId, LEARNER, "[]")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ATTEMPT_NOT_IN_PROGRESS"));
    }

    @Test
    void anOptionFromAnotherQuestionIs400() throws Exception {
        long quizId = createPublishedQuiz(1L, null, null);
        ResultActions started = start(quizId, LEARNER);
        long q1 = readLong(started, "$.assessment.questions[0].id");
        long q2Option = readLong(started, "$.assessment.questions[1].options[0].id");

        submit(readLong(started, "$.attemptId"), LEARNER,
                "[{\"questionId\": " + q1 + ", \"selectedOptionId\": " + q2Option + "}]")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ANSWER"));
    }

    // ------------------------------------------------------------------ lifecycle + due date

    @Test
    void aClosedQuizTakesNoNewAttempts_reopeningAllowsThemAgain() throws Exception {
        long quizId = createPublishedQuiz(2L, null, null);
        lifecycle(quizId, "close").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED"));

        // Learners still see it (for their results), but can't start.
        getAs("/api/v1/assessments/{id}", LEARNER, UserRole.LEARNER, quizId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptingAttempts").value(false));
        start(quizId, LEARNER)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ASSESSMENT_NOT_ACCEPTING_ATTEMPTS"));

        lifecycle(quizId, "reopen").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PUBLISHED"));
        start(quizId, LEARNER).andExpect(status().isCreated());
    }

    @Test
    void afterTheDueDateNoNewAttempts_andReopeningIsBlockedUntilTheDateChanges() throws Exception {
        long quizId = createPublishedQuiz(2L, null, "2026-12-04T12:00:00Z");
        start(quizId, OTHER_LEARNER).andExpect(status().isCreated());   // before the due date: fine

        CLOCK.set(java.time.Instant.parse("2026-12-04T12:00:01Z"));
        getAs("/api/v1/courses/{courseId}/assessments", LEARNER, UserRole.LEARNER, COURSE)
                .andExpect(jsonPath("$[0].acceptingAttempts").value(false));
        start(quizId, LEARNER)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ASSESSMENT_NOT_ACCEPTING_ATTEMPTS"));

        lifecycle(quizId, "close").andExpect(status().isOk());
        lifecycle(quizId, "reopen")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));

        // Move the due date into the future -> reopen works and learners can start again.
        call(patch("/api/v1/assessments/{id}/settings", quizId), TRAINER, UserRole.TRAINER,
                "{\"maxAttempts\": 2, \"timeLimitMinutes\": null, \"dueAt\": \"2026-12-10T12:00:00Z\"}")
                .andExpect(status().isOk());
        lifecycle(quizId, "reopen").andExpect(status().isOk());
        start(quizId, LEARNER).andExpect(status().isCreated());
    }

    @Test
    void wrongLifecycleStepsAre409() throws Exception {
        long quizId = createQuiz(quizJson("Draft", 1L, null, null));

        lifecycle(quizId, "close").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
        lifecycle(quizId, "publish").andExpect(status().isOk());
        lifecycle(quizId, "publish").andExpect(status().isConflict());
        lifecycle(quizId, "archive").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ARCHIVED"));
        lifecycle(quizId, "reopen").andExpect(status().isConflict());
    }

    @Test
    void anArchivedQuizIsHiddenFromLearners() throws Exception {
        long quizId = createPublishedQuiz(1L, null, null);
        lifecycle(quizId, "archive").andExpect(status().isOk());

        getAs("/api/v1/courses/{courseId}/assessments", LEARNER, UserRole.LEARNER, COURSE)
                .andExpect(jsonPath("$.length()").value(0));
        getAs("/api/v1/assessments/{id}", LEARNER, UserRole.LEARNER, quizId)
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ visibility

    @Test
    void aDraftIs404ForLearners() throws Exception {
        long quizId = createQuiz(quizJson("Secret draft", 1L, null, null));

        getAs("/api/v1/assessments/{id}", LEARNER, UserRole.LEARNER, quizId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ASSESSMENT_NOT_FOUND"));
        start(quizId, LEARNER).andExpect(status().isNotFound());
        getAs("/api/v1/courses/{courseId}/assessments", LEARNER, UserRole.LEARNER, COURSE)
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void aSoftDeletedQuizDisappears_butItsAttemptsAreKept() throws Exception {
        long quizId = createPublishedQuiz(1L, null, null);
        long attemptId = readLong(start(quizId, LEARNER), "$.attemptId");
        submit(attemptId, LEARNER, "[]").andExpect(status().isOk());

        deleteAs("/api/v1/assessments/{id}", TRAINER, UserRole.TRAINER, quizId).andExpect(status().isNoContent());

        getAs("/api/v1/assessments/{id}", LEARNER, UserRole.LEARNER, quizId).andExpect(status().isNotFound());
        getAs("/api/v1/assessments/{id}", TRAINER, UserRole.TRAINER, quizId).andExpect(status().isNotFound());
        getAs("/api/v1/courses/{courseId}/assessments", TRAINER, UserRole.TRAINER, COURSE)
                .andExpect(jsonPath("$.length()").value(0));
        // Soft delete: the row and the attempt are still in the database.
        org.assertj.core.api.Assertions.assertThat(jdbc.queryForObject(
                "SELECT is_active FROM assessment WHERE assessment_id = ?", Boolean.class, quizId)).isFalse();
        org.assertj.core.api.Assertions.assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM attempt WHERE attempt_id = ?", Long.class, attemptId)).isEqualTo(1L);
    }

    @Test
    void anUnknownCourseOrQuizIs404() throws Exception {
        getAs("/api/v1/courses/{courseId}/assessments", TRAINER, UserRole.TRAINER, 999)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"));
        getAs("/api/v1/assessments/{id}", TRAINER, UserRole.TRAINER, 999_999)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ASSESSMENT_NOT_FOUND"));
    }

    @Test
    void codingQuestionsAreRefusedWhileCodingIsSwitchedOff() throws Exception {
        // This context runs with assessment.coding.enabled at its default (false), like test/stage/prod.
        String coding = """
                {"title": "Code", "passingScore": 50, "maxAttempts": 1, "questions": [
                  {"prompt": "Print 1", "type": "CODING", "points": 1, "language": "JAVA",
                   "testCases": [{"input": "", "expectedOutput": "1", "sample": true}]}]}""";

        call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                        "/api/v1/courses/{courseId}/assessments", COURSE), TRAINER, UserRole.TRAINER, coding)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_QUESTION"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("not enabled")));
    }

    @Test
    void anInvalidQuizIs400WithFieldErrors() throws Exception {
        call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                        "/api/v1/courses/{courseId}/assessments", COURSE), TRAINER, UserRole.TRAINER,
                "{\"title\": \"\", \"passingScore\": 150, \"maxAttempts\": 1, \"questions\": []}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(3));
    }
}
