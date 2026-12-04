package com.revature.lms.assessment.integration;

import com.jayway.jsonpath.JsonPath;
import com.revature.lms.assessment.domain.enums.UserRole;
import com.revature.lms.assessment.presentation.WebTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Clock;
import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base for the INTEGRATION tests: the whole application starts (real controllers, security chain, services,
 * JPA repositories, JDBC gateways), and every request carries a REAL signed JWT in the Identity module's
 * format - nothing is mocked. Only two things are test-only:
 * <ul>
 *   <li>the database: an in-memory H2 with a "monolith" schema holding minimal course/enrollment tables
 *       (those belong to other modules; my JDBC gateways read them), refilled before every test;</li>
 *   <li>the clock: "assessmentClock" is replaced by a {@link MutableClock}, so time limits and due dates can be
 *       tested by moving time forward instead of waiting.</li>
 * </ul>
 * People (match the tokens): trainer 5 owns course 1, trainer 6 owns course 2, admin 1.
 * Learners 7 and 8 are ACTIVE in course 1; learner 9 is not enrolled; learner 10 DROPPED course 1.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        WebTestSupport.SECRET_PROPERTY,
        WebTestSupport.ISSUER_PROPERTY,
        "spring.datasource.url=jdbc:h2:mem:m5_integration;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS monolith",
        "spring.jpa.show-sql=false"
})
public abstract class IntegrationTestSupport {

    public static final long ADMIN = 1L;
    public static final long TRAINER = 5L;
    public static final long OTHER_TRAINER = 6L;
    public static final long LEARNER = 7L;
    public static final long OTHER_LEARNER = 8L;
    public static final long NOT_ENROLLED = 9L;
    public static final long DROPPED = 10L;
    public static final long COURSE = 1L;
    public static final long OTHER_COURSE = 2L;

    /** "Now" at the start of every test. */
    public static final Instant START = Instant.parse("2026-12-04T10:00:00Z");

    protected static final MutableClock CLOCK = new MutableClock(START);

    /** Replaces the module's "assessmentClock" bean (made by the static method of the same name below). */
    @TestBean
    protected Clock assessmentClock;

    static Clock assessmentClock() {
        return CLOCK;
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @BeforeEach
    protected void resetDataAndClock() {
        CLOCK.set(START);
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS monolith.course (
                    course_id bigint PRIMARY KEY, trainer_id bigint NOT NULL, name varchar(155) NOT NULL,
                    is_active boolean NOT NULL DEFAULT true)""");
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS monolith.enrollment (
                    user_id bigint NOT NULL, course_id bigint NOT NULL, status varchar(20) NOT NULL)""");
        for (String table : new String[] {"attempt_answer", "attempt", "question_test_case", "question_option",
                "question", "assessment", "monolith.enrollment", "monolith.course"}) {
            jdbc.execute("DELETE FROM " + table);
        }
        jdbc.update("INSERT INTO monolith.course (course_id, trainer_id, name) VALUES (1, 5, 'Java Fundamentals'), "
                + "(2, 6, 'Spring Boot REST APIs')");
        jdbc.update("INSERT INTO monolith.enrollment (user_id, course_id, status) VALUES (7, 1, 'ACTIVE'), "
                + "(8, 1, 'ACTIVE'), (10, 1, 'DROPPED')");
    }

    // ------------------------------------------------------------------ requests with real tokens

    public static String bearer(long userId, UserRole role) {
        return "Bearer " + WebTestSupport.mintToken(WebTestSupport.SECRET_BASE64,
                claims -> claims.subject(String.valueOf(userId)).claim("role", role.name()));
    }

    protected ResultActions call(MockHttpServletRequestBuilder request, long userId, UserRole role) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, bearer(userId, role)));
    }

    protected ResultActions call(MockHttpServletRequestBuilder request, long userId, UserRole role, String json)
            throws Exception {
        return call(request.contentType(MediaType.APPLICATION_JSON).content(json), userId, role);
    }

    protected static String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }

    protected static <T> T read(ResultActions result, String jsonPath) throws Exception {
        return JsonPath.read(body(result), jsonPath);
    }

    protected static long readLong(ResultActions result, String jsonPath) throws Exception {
        return ((Number) read(result, jsonPath)).longValue();
    }

    // ------------------------------------------------------------------ the usual steps

    /**
     * A 2-question quiz (total 3 points, pass mark 60%):
     * Q1 single choice, 2 points - "int" is right; Q2 true/false, 1 point - "True" is right.
     */
    public static String quizJson(String title, Long maxAttempts, Long timeLimitMinutes, String dueAt) {
        return """
                {"title": "%s", "description": "Integration test quiz", "passingScore": 60,
                 "maxAttempts": %d, "timeLimitMinutes": %s, "dueAt": %s,
                 "questions": [
                   {"prompt": "Which type holds whole numbers?", "type": "SINGLE_CHOICE", "points": 2,
                    "options": [{"text": "int", "correct": true}, {"text": "String", "correct": false},
                                {"text": "boolean", "correct": false}]},
                   {"prompt": "Java is statically typed.", "type": "TRUE_FALSE", "points": 1,
                    "options": [{"text": "True", "correct": true}, {"text": "False", "correct": false}]}
                 ]}""".formatted(title, maxAttempts,
                timeLimitMinutes == null ? "null" : timeLimitMinutes.toString(),
                dueAt == null ? "null" : "\"" + dueAt + "\"");
    }

    protected long createQuiz(String json) throws Exception {
        return readLong(call(post("/api/v1/courses/{courseId}/assessments", COURSE), TRAINER, UserRole.TRAINER, json)
                .andExpect(status().isCreated()), "$.id");
    }

    protected long createPublishedQuiz(Long maxAttempts, Long timeLimitMinutes, String dueAt) throws Exception {
        long id = createQuiz(quizJson("Java Basics", maxAttempts, timeLimitMinutes, dueAt));
        lifecycle(id, "publish").andExpect(status().isOk());
        return id;
    }

    protected ResultActions lifecycle(long quizId, String action) throws Exception {
        return call(patch("/api/v1/assessments/{id}/{action}", quizId, action), TRAINER, UserRole.TRAINER);
    }

    protected ResultActions start(long quizId, long learnerId) throws Exception {
        return call(post("/api/v1/assessments/{id}/attempts", quizId), learnerId, UserRole.LEARNER);
    }

    protected ResultActions submit(long attemptId, long learnerId, String answersJson) throws Exception {
        return call(post("/api/v1/attempts/{id}/submit", attemptId), learnerId, UserRole.LEARNER,
                "{\"answers\": " + answersJson + "}");
    }

    /**
     * Answers built from the START response (the learner's own view): for each question the option with this
     * text. Shows the IDs a real browser would use - the learner never sees which option is correct.
     */
    protected static String answersByText(ResultActions started, String... optionTexts) throws Exception {
        StringBuilder json = new StringBuilder("[");
        for (int q = 0; q < optionTexts.length; q++) {
            long questionId = readLong(started, "$.assessment.questions[" + q + "].id");
            java.util.List<Number> ids = read(started,
                    "$.assessment.questions[" + q + "].options[?(@.text == '" + optionTexts[q] + "')].id");
            json.append(q == 0 ? "" : ",")
                    .append("{\"questionId\": ").append(questionId)
                    .append(", \"selectedOptionId\": ").append(ids.getFirst().longValue()).append("}");
        }
        return json.append("]").toString();
    }

    protected ResultActions getAs(String url, long userId, UserRole role, Object... vars) throws Exception {
        return call(get(url, vars), userId, role);
    }

    protected ResultActions deleteAs(String url, long userId, UserRole role, Object... vars) throws Exception {
        return call(delete(url, vars), userId, role);
    }

    protected ResultActions putAs(String url, long userId, UserRole role, String json, Object... vars) throws Exception {
        return call(put(url, vars), userId, role, json);
    }
}
