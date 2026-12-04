package com.revature.lms.assessment.repository;

import com.revature.lms.assessment.application.service.CourseGateway.CourseSummary;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests my own implementations of the two gateways (course + enrolment) with real SQL
 * on the in-memory H2 database. The data is in src/test/resources/assessment/gateway-test-data.sql:
 * course 100 (trainer 5, active), course 200 (inactive); learner 7 ACTIVE, 8 COMPLETED, 9 CANCELLED in 100.
 */
@JdbcTest
@ActiveProfiles("test")
@Import({JdbcCourseGateway.class, JdbcLearnerEnrollmentGateway.class})
@Sql("/assessment/gateway-test-data.sql")
class AssessmentJdbcGatewaysTest {

    @Autowired
    private JdbcCourseGateway courseGateway;

    @Autowired
    private JdbcLearnerEnrollmentGateway enrollmentGateway;

    @Test
    void findsAnActiveCourseWithItsTrainer() {
        assertThat(courseGateway.findCourse(100L))
                .contains(new CourseSummary(100L, 5L, "Java Fundamentals"));
    }

    @Test
    void unknownCourseIsEmpty() {
        assertThat(courseGateway.findCourse(999L)).isEmpty();
    }

    @Test
    void softDeletedCourseIsTreatedAsMissing() {
        assertThat(courseGateway.findCourse(200L)).isEmpty();
    }

    @Test
    void learnerWithAnActiveEnrollmentIsEnrolled() {
        assertThat(enrollmentGateway.isActivelyEnrolled(7L, 100L)).isTrue();
    }

    @Test
    void completedOrCancelledEnrollmentDoesNotCount() {
        assertThat(enrollmentGateway.isActivelyEnrolled(8L, 100L)).isFalse();
        assertThat(enrollmentGateway.isActivelyEnrolled(9L, 100L)).isFalse();
    }

    @Test
    void learnerWithoutEnrollmentOrInAnotherCourseIsNotEnrolled() {
        assertThat(enrollmentGateway.isActivelyEnrolled(42L, 100L)).isFalse();
        assertThat(enrollmentGateway.isActivelyEnrolled(7L, 200L)).isFalse();
    }
}
