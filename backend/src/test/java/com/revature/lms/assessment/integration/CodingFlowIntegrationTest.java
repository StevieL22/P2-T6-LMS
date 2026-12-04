package com.revature.lms.assessment.integration;

import com.revature.lms.assessment.domain.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CODING questions end to end with the REAL runner (javac + a separate java process per test case).
 * Coding is switched on for THIS test class only - everywhere else in the tests it stays off, like in prod.
 */
@TestPropertySource(properties = "assessment.coding.enabled=true")
class CodingFlowIntegrationTest extends IntegrationTestSupport {

    private static final String CODING_QUIZ = """
            {"title": "Java Coding", "passingScore": 50, "maxAttempts": 3, "questions": [
              {"prompt": "Greeting: read a name, print Hello, <name>", "type": "CODING", "points": 9,
               "language": "JAVA",
               "starterCode": "public class Main {\\n    public static void main(String[] args) {\\n    }\\n}",
               "testCases": [
                 {"input": "Ada", "expectedOutput": "Hello, Ada", "sample": true},
                 {"input": "Linus", "expectedOutput": "Hello, Linus", "sample": false},
                 {"input": "Grace", "expectedOutput": "Hello, Grace", "sample": false}]},
              {"prompt": "Which Scanner method reads a whole line?", "type": "SINGLE_CHOICE", "points": 1,
               "options": [{"text": "nextLine()", "correct": true}, {"text": "next()", "correct": false}]}
            ]}""";

    /** Right for every name except one hidden test case -> 2 of 3 tests pass. */
    private static final String ALMOST_RIGHT = """
            import java.util.Scanner;
            public class Main {
                public static void main(String[] args) {
                    String name = new Scanner(System.in).nextLine().trim();
                    System.out.println(name.startsWith("G") ? "Hi " + name : "Hello, " + name);
                }
            }
            """;

    private static String json(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    @Test
    void trainerAddsTests_learnerRunsSamples_submitGetsPartialCredit() throws Exception {
        // Trainer: create + publish. The trainer's view lists every test case, marked sample/hidden.
        long quizId = readLong(call(post("/api/v1/courses/{courseId}/assessments", COURSE), TRAINER, UserRole.TRAINER,
                CODING_QUIZ)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.questions[0].testCases.length()").value(3))
                .andExpect(jsonPath("$.questions[0].testCases[1].sample").value(false)), "$.id");
        lifecycle(quizId, "publish").andExpect(status().isOk());

        // Learner: sees the sample and only a COUNT of hidden tests.
        ResultActions started = start(quizId, LEARNER)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assessment.questions[0].sampleTests[0].input").value("Ada"))
                .andExpect(jsonPath("$.assessment.questions[0].hiddenTestCount").value(2))
                .andExpect(jsonPath("$.assessment.questions[0].testCases").doesNotExist());
        assertThat(body(started)).doesNotContain("Linus").doesNotContain("Grace");
        String learnerView = body(getAs("/api/v1/assessments/{id}", LEARNER, UserRole.LEARNER, quizId));
        assertThat(learnerView).doesNotContain("Linus").doesNotContain("Grace").doesNotContain("\"correct\"");

        long attemptId = readLong(started, "$.attemptId");
        long codingId = readLong(started, "$.assessment.questions[0].id");
        long choiceId = readLong(started, "$.assessment.questions[1].id");
        String runUrl = "/api/v1/attempts/{attemptId}/questions/{questionId}/run";

        // Run samples: a compile error first...
        call(post(runUrl, attemptId, codingId), LEARNER, UserRole.LEARNER, "{\"code\": \"public class Main {\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compiled").value(false))
                .andExpect(jsonPath("$.compileError").isNotEmpty());
        // ...then the real code: the SAMPLE passes (only the sample is run).
        String sampleRun = body(call(post(runUrl, attemptId, codingId), LEARNER, UserRole.LEARNER,
                "{\"code\": " + json(ALMOST_RIGHT) + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compiled").value(true))
                .andExpect(jsonPath("$.results.length()").value(1))
                .andExpect(jsonPath("$.results[0].passed").value(true))
                .andExpect(jsonPath("$.results[0].outcome").value("OK")));
        assertThat(sampleRun).doesNotContain("Linus").doesNotContain("Hello, Grace");

        // Submit: ALL tests run -> 2 of 3 pass -> 9 * 2 / 3 = 6 points; the choice answer adds 1 -> 7/10 = 70%.
        long nextLine = readLong(started, "$.assessment.questions[1].options[0].id");
        String result = body(submit(attemptId, LEARNER, "[{\"questionId\": " + codingId + ", \"code\": " + json(ALMOST_RIGHT)
                + "}, {\"questionId\": " + choiceId + ", \"selectedOptionId\": " + nextLine + "}]")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answers[0].testsPassed").value(2))
                .andExpect(jsonPath("$.answers[0].testsTotal").value(3))
                .andExpect(jsonPath("$.answers[0].pointsAwarded").value(6))
                .andExpect(jsonPath("$.answers[0].correct").value(false))
                .andExpect(jsonPath("$.answers[0].selectedOptionId").doesNotExist())
                .andExpect(jsonPath("$.answers[1].testsPassed").doesNotExist())
                .andExpect(jsonPath("$.earnedPoints").value(7))
                .andExpect(jsonPath("$.totalPoints").value(10))
                .andExpect(jsonPath("$.score").value(70))
                .andExpect(jsonPath("$.passed").value(true)));
        // Counts only: the hidden inputs/expected outputs are never in the result.
        assertThat(result).doesNotContain("Linus").doesNotContain("Hello, Grace");

        // The trainer sees the stored code answer with its counts.
        getAs("/api/v1/attempts/{id}", TRAINER, UserRole.TRAINER, attemptId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answers[0].code").value(ALMOST_RIGHT))
                .andExpect(jsonPath("$.answers[0].testsPassed").value(2));
    }

    @Test
    void runSamplesIsOnlyForCodingQuestionsOfMyOpenAttempt() throws Exception {
        long quizId = readLong(call(post("/api/v1/courses/{courseId}/assessments", COURSE), TRAINER, UserRole.TRAINER,
                CODING_QUIZ), "$.id");
        lifecycle(quizId, "publish");
        ResultActions started = start(quizId, LEARNER);
        long attemptId = readLong(started, "$.attemptId");
        long codingId = readLong(started, "$.assessment.questions[0].id");
        long choiceId = readLong(started, "$.assessment.questions[1].id");
        String runUrl = "/api/v1/attempts/{attemptId}/questions/{questionId}/run";
        String code = "{\"code\": " + json(ALMOST_RIGHT) + "}";

        call(post(runUrl, attemptId, choiceId), LEARNER, UserRole.LEARNER, code)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ANSWER"));
        call(post(runUrl, attemptId, codingId), OTHER_LEARNER, UserRole.LEARNER, code)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_ATTEMPT_OWNER"));
        call(post(runUrl, attemptId, codingId), TRAINER, UserRole.TRAINER, code)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        call(post(runUrl, attemptId, codingId), LEARNER, UserRole.LEARNER, "{\"code\": \"  \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
}
