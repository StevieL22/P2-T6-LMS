package com.revature.lms.assessment.repository;

import com.revature.lms.assessment.AssessmentFixtures;
import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.entity.Attempt;
import com.revature.lms.assessment.domain.entity.AttemptAnswer;
import com.revature.lms.assessment.domain.entity.Question;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Proves the Flyway migrations (V1 + V5 + V5_1 + V5_2 + V5_3) and the JPA entities match on REAL PostgreSQL.
 *
 * Why this test exists: the normal test profile uses H2 and builds tables from the entities, so it
 * can never notice a wrong migration. Here Flyway builds the schema and Hibernate runs with
 * ddl-auto=validate, exactly like the dev profile: if one column name or type differs, the test fails.
 * It also checks the rules the database itself enforces (CHECK, UNIQUE and FOREIGN KEY constraints).
 *
 * It uses its own database, lms_m5_test (created if missing, wiped and migrated on every run), so it
 * never touches lms_dev. It only runs when POSTGRES_PASSWORD is set; otherwise JUnit reports it skipped.
 */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@EnabledIfEnvironmentVariable(named = "POSTGRES_PASSWORD", matches = ".+")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5432/" + AssessmentSchemaPostgresTest.DATABASE,
        "spring.datasource.driver-class-name=org.postgresql.Driver",
        "spring.datasource.username=${POSTGRES_USERNAME:postgres}",
        "spring.datasource.password=${POSTGRES_PASSWORD}",
        "spring.flyway.enabled=true",
        "spring.flyway.schemas=monolith",
        "spring.flyway.default-schema=monolith",
        "spring.flyway.clean-disabled=false",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.default_schema=monolith"
})
class AssessmentSchemaPostgresTest {

    static final String DATABASE = "lms_m5_test";

    /** Start every run from an empty schema, so the migrations are tested from scratch. */
    @TestConfiguration
    static class CleanThenMigrate {
        @Bean
        FlywayMigrationStrategy cleanThenMigrate() {
            return flyway -> {
                flyway.clean();
                flyway.migrate();
            };
        }
    }

    @BeforeAll
    static void createTestDatabaseIfMissing() throws SQLException {
        String user = System.getenv().getOrDefault("POSTGRES_USERNAME", "postgres");
        String password = System.getenv("POSTGRES_PASSWORD");
        try (Connection connection = DriverManager.getConnection("jdbc:postgresql://localhost:5432/postgres", user, password);
             Statement statement = connection.createStatement();
             ResultSet exists = statement.executeQuery("SELECT 1 FROM pg_database WHERE datname = '" + DATABASE + "'")) {
            if (!exists.next()) {
                statement.execute("CREATE DATABASE " + DATABASE);
            }
        }
    }

    @Autowired
    private AssessmentRepository assessmentRepository;

    @Autowired
    private AttemptRepository attemptRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Long trainerId;
    private Long learnerId;
    private Long courseId;

    @BeforeEach
    void insertTrainerLearnerAndCourse() {
        trainerId = insertUser("trainer@m5.test", "Tina");
        learnerId = insertUser("learner@m5.test", "Leo");
        courseId = ((Number) entityManager.getEntityManager().createNativeQuery("""
                INSERT INTO monolith.course (trainer_id, name, status)
                VALUES (?1, 'Java Fundamentals', 'PUBLISHED') RETURNING course_id
                """).setParameter(1, trainerId).getSingleResult()).longValue();
    }

    @Test
    void entitiesMatchTheMigratedTablesAndRoundTripThroughPostgres() {
        // If this test even starts, Hibernate's validate step already passed for every entity.
        Assessment quiz = assessmentRepository.saveAndFlush(AssessmentFixtures.javaQuiz(courseId, trainerId));
        Question q1 = quiz.getQuestions().get(0);
        Attempt attempt = AssessmentFixtures.attempt(quiz, learnerId, 1, OffsetDateTime.now());
        attempt.addAnswer(AttemptAnswer.builder()
                .questionId(q1.getId()).selectedOptionId(q1.getOptions().get(0).getId())
                .correct(true).pointsAwarded(2L).build());
        Long attemptId = attemptRepository.saveAndFlush(attempt).getId();
        entityManager.clear();

        Attempt loaded = attemptRepository.findById(attemptId).orElseThrow();
        assertThat(loaded.getAnswers()).hasSize(1);
        assertThat(assessmentRepository.findById(quiz.getId()).orElseThrow().getQuestions()).hasSize(2);
    }

    @Test
    void databaseRejectsTheSameAttemptNumberTwice() {
        Assessment quiz = assessmentRepository.saveAndFlush(AssessmentFixtures.javaQuiz(courseId, trainerId));
        attemptRepository.saveAndFlush(AssessmentFixtures.attempt(quiz, learnerId, 1, OffsetDateTime.now()));

        assertThatThrownBy(() -> attemptRepository.saveAndFlush(AssessmentFixtures.attempt(quiz, learnerId, 1, OffsetDateTime.now())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsAnAnswerWhoseOptionBelongsToAnotherQuestion() {
        Assessment quiz = assessmentRepository.saveAndFlush(AssessmentFixtures.javaQuiz(courseId, trainerId));
        Question q1 = quiz.getQuestions().get(0);
        Question q2 = quiz.getQuestions().get(1);
        Attempt attempt = AssessmentFixtures.attempt(quiz, learnerId, 1, OffsetDateTime.now());
        attempt.addAnswer(AttemptAnswer.builder()
                .questionId(q1.getId()).selectedOptionId(q2.getOptions().get(0).getId()) // wrong question's option
                .correct(false).pointsAwarded(0L).build());

        assertThatThrownBy(() -> attemptRepository.saveAndFlush(attempt))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsAnUnknownAssessmentStatus() {
        Assessment quiz = assessmentRepository.saveAndFlush(AssessmentFixtures.javaQuiz(courseId, trainerId));

        assertThatThrownBy(() -> entityManager.getEntityManager()
                .createNativeQuery("UPDATE monolith.assessment SET status = 'OPEN' WHERE assessment_id = ?1")
                .setParameter(1, quiz.getId())
                .executeUpdate())
                .isInstanceOf(PersistenceException.class);
    }

    // ---- step 2b: V5_2 (CLOSED status, timing, in-progress attempts)

    @Test
    void databaseAcceptsTheClosedStatusAndTimingColumns() {
        Assessment quiz = assessmentRepository.saveAndFlush(AssessmentFixtures.javaQuiz(courseId, trainerId));

        int updated = entityManager.getEntityManager().createNativeQuery("""
                UPDATE monolith.assessment
                SET status = 'CLOSED', time_limit_minutes = 20, due_at = now() + interval '7 days'
                WHERE assessment_id = ?1
                """).setParameter(1, quiz.getId()).executeUpdate();

        assertThat(updated).isEqualTo(1);
    }

    @Test
    void databaseRejectsATimeLimitOfZeroMinutes() {
        Assessment quiz = assessmentRepository.saveAndFlush(AssessmentFixtures.javaQuiz(courseId, trainerId));

        assertThatThrownBy(() -> entityManager.getEntityManager()
                .createNativeQuery("UPDATE monolith.assessment SET time_limit_minutes = 0 WHERE assessment_id = ?1")
                .setParameter(1, quiz.getId())
                .executeUpdate())
                .isInstanceOf(PersistenceException.class);
    }

    @Test
    void databaseAllowsOnlyOneInProgressAttemptPerLearnerAndQuiz() {
        Assessment quiz = assessmentRepository.saveAndFlush(AssessmentFixtures.javaQuiz(courseId, trainerId));
        OffsetDateTime now = OffsetDateTime.now();
        attemptRepository.saveAndFlush(AssessmentFixtures.inProgressAttempt(quiz, learnerId, 1, now, now.plusMinutes(15)));

        // Two browser tabs pressing "Start" at the same time must not create two open attempts.
        assertThatThrownBy(() -> attemptRepository.saveAndFlush(
                AssessmentFixtures.inProgressAttempt(quiz, learnerId, 2, now, now.plusMinutes(15))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsASubmittedAttemptWithoutAScore() {
        Assessment quiz = assessmentRepository.saveAndFlush(AssessmentFixtures.javaQuiz(courseId, trainerId));
        Attempt broken = AssessmentFixtures.attempt(quiz, learnerId, 1, OffsetDateTime.now());
        broken.setEarnedPoints(null);
        broken.setPassed(null);

        assertThatThrownBy(() -> attemptRepository.saveAndFlush(broken))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---- Task C: V5_3 (CODING questions, test cases, code answers)

    @Test
    void codingQuestionsTestCasesAndCodeAnswersRoundTrip() {
        Assessment quiz = AssessmentFixtures.javaQuiz(courseId, trainerId);
        quiz.addQuestion(AssessmentFixtures.codingQuestion(9L));
        quiz = assessmentRepository.saveAndFlush(quiz);
        Question coding = quiz.getQuestions().get(2);
        Attempt attempt = AssessmentFixtures.attempt(quiz, learnerId, 1, OffsetDateTime.now());
        attempt.addAnswer(AttemptAnswer.builder()
                .questionId(coding.getId()).codeAnswer("public class Main {}")
                .testsPassed(1L).testsTotal(3L).correct(false).pointsAwarded(3L).build());
        Long attemptId = attemptRepository.saveAndFlush(attempt).getId();
        entityManager.clear();

        AttemptAnswer loaded = attemptRepository.findById(attemptId).orElseThrow().getAnswers().getFirst();
        assertThat(loaded.getSelectedOptionId()).isNull();
        assertThat(loaded.getCodeAnswer()).isEqualTo("public class Main {}");
        assertThat(assessmentRepository.findById(quiz.getId()).orElseThrow().getQuestions().get(2).getTestCases())
                .hasSize(3);
    }

    @Test
    void databaseRejectsAnAnswerWithBothAnOptionAndCode() {
        Assessment quiz = assessmentRepository.saveAndFlush(AssessmentFixtures.javaQuiz(courseId, trainerId));
        Question q1 = quiz.getQuestions().get(0);
        Attempt attempt = AssessmentFixtures.attempt(quiz, learnerId, 1, OffsetDateTime.now());
        attempt.addAnswer(AttemptAnswer.builder()
                .questionId(q1.getId()).selectedOptionId(q1.getOptions().get(0).getId()).codeAnswer("x")
                .correct(true).pointsAwarded(2L).build());

        assertThatThrownBy(() -> attemptRepository.saveAndFlush(attempt))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsACodingQuestionWithoutALanguage() {
        Assessment quiz = assessmentRepository.saveAndFlush(AssessmentFixtures.javaQuiz(courseId, trainerId));

        assertThatThrownBy(() -> entityManager.getEntityManager()
                .createNativeQuery("UPDATE monolith.question SET question_type = 'CODING' WHERE assessment_id = ?1")
                .setParameter(1, quiz.getId())
                .executeUpdate())
                .isInstanceOf(PersistenceException.class);
    }

    private Long insertUser(String email, String firstName) {
        return ((Number) entityManager.getEntityManager().createNativeQuery("""
                INSERT INTO monolith."user" (email, password_hash, first_name, last_name)
                VALUES (?1, 'not-a-real-hash', ?2, 'Test') RETURNING user_id
                """).setParameter(1, email).setParameter(2, firstName).getSingleResult()).longValue();
    }
}
