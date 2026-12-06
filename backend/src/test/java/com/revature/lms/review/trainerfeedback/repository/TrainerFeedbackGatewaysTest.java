package com.revature.lms.review.trainerfeedback.repository;

import com.revature.lms.review.ReviewH2;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Who may answer a feedback request: learners enrolled in the course with M4 status ACTIVE or COMPLETED
 * (read-only SQL on monolith.enrollment; foreign-tables.sql: learner 7 COMPLETED 1 + 3, ACTIVE 2;
 * learner 8 COMPLETED 1; learner 9 CANCELLED 1).
 */
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@JdbcTest(properties = {
        ReviewH2.DRIVER, ReviewH2.USER, ReviewH2.PASSWORD, ReviewH2.SQL_INIT_OFF, ReviewH2.FLYWAY_OFF,
        "spring.datasource.url=jdbc:h2:mem:tf-gateways;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS monolith"
})
@Import(JdbcFeedbackEnrollmentGateway.class)
@Sql(ReviewH2.FOREIGN_TABLES_SQL)
class TrainerFeedbackGatewaysTest {

    @Autowired
    private JdbcFeedbackEnrollmentGateway enrollments;

    @Test
    void activeAndCompletedLearnersAreEnrolledCancelledAndStrangersAreNot() {
        assertThat(enrollments.isEnrolled(7L, 1L)).isTrue();   // COMPLETED
        assertThat(enrollments.isEnrolled(7L, 2L)).isTrue();   // ACTIVE
        assertThat(enrollments.isEnrolled(9L, 1L)).isFalse();  // CANCELLED
        assertThat(enrollments.isEnrolled(8L, 3L)).isFalse();  // not enrolled
    }

    @Test
    void listsTheCoursesOfALearner() {
        assertThat(enrollments.enrolledCourseIds(7L)).containsExactly(1L, 2L, 3L);
        assertThat(enrollments.enrolledCourseIds(9L)).isEmpty();
    }

    @Test
    void listsTheLearnersOfACourse() {
        assertThat(enrollments.enrolledLearnerIds(1L)).containsExactly(7L, 8L);
        assertThat(enrollments.enrolledLearnerIds(4L)).isEmpty();
    }
}
