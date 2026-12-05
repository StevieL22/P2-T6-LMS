package com.revature.lms.review.repository;

import com.revature.lms.review.ReviewH2;
import com.revature.lms.review.application.service.CourseGateway.CourseInfo;
import com.revature.lms.review.application.service.EnrollmentGateway.CompletedEnrollment;
import com.revature.lms.review.application.service.EnrollmentGateway.EnrollmentInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.jdbc.Sql;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** The JdbcTemplate gateways that read M4's enrollment table and M2's course table. */
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@JdbcTest(properties = {
        ReviewH2.DRIVER, ReviewH2.USER, ReviewH2.PASSWORD, ReviewH2.SQL_INIT_OFF, ReviewH2.FLYWAY_OFF,
        "spring.datasource.url=jdbc:h2:mem:review-gateways;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS monolith"
})
@Import({JdbcReviewEnrollmentGateway.class, JdbcReviewCourseGateway.class})
@Sql(ReviewH2.FOREIGN_TABLES_SQL)
class ReviewGatewaysTest {

    @Autowired
    private JdbcReviewEnrollmentGateway enrollments;

    @Autowired
    private JdbcReviewCourseGateway courses;

    @Test
    void findsAnEnrolmentWithItsStatus() {
        EnrollmentInfo info = enrollments.findById(11L).orElseThrow();

        assertThat(info.enrollmentId()).isEqualTo(11L);
        assertThat(info.userId()).isEqualTo(7L);
        assertThat(info.courseId()).isEqualTo(1L);
        assertThat(info.status()).isEqualTo("COMPLETED");
        assertThat(info.completedAt()).isNotNull();
        assertThat(info.isCompleted()).isTrue();
    }

    @Test
    void activeAndCancelledEnrolmentsAreNotCompleted() {
        assertThat(enrollments.findById(12L).orElseThrow().isCompleted()).isFalse();
        assertThat(enrollments.findById(31L).orElseThrow().isCompleted()).isFalse();
    }

    @Test
    void missingEnrolmentIsEmpty() {
        assertThat(enrollments.findById(999L)).isEmpty();
    }

    @Test
    void listsALearnersCompletedEnrolmentsWithCourseNamesNewestFirst() {
        List<CompletedEnrollment> completed = enrollments.findCompletedByUser(7L);

        assertThat(completed).extracting(CompletedEnrollment::enrollmentId).containsExactly(13L, 11L);
        assertThat(completed.getFirst().courseId()).isEqualTo(3L);
        assertThat(completed.getFirst().courseName()).isEqualTo("React Basics");
        assertThat(completed.getFirst().completedAt()).isNotNull();
        assertThat(enrollments.findCompletedByUser(9L)).isEmpty();
    }

    @Test
    void findsACourseWithItsTrainer() {
        Optional<CourseInfo> course = courses.findById(1L);

        assertThat(course).contains(new CourseInfo(1L, 5L, "Java Fundamentals", true));
        assertThat(courses.findById(4L).orElseThrow().active()).isFalse();
        assertThat(courses.findById(999L)).isEmpty();
    }

    @Test
    void listsATrainersActiveCoursesByName() {
        assertThat(courses.findActiveByTrainer(5L)).extracting(CourseInfo::courseId).containsExactly(1L, 2L);
        assertThat(courses.findActiveByTrainer(42L)).isEmpty();
    }

    @Test
    void listsAllActiveCoursesForAdmins() {
        assertThat(courses.findAllActive()).extracting(CourseInfo::courseId).containsExactly(1L, 3L, 2L);
    }

    @Test
    void looksUpCourseNamesInOneQuery() {
        Map<Long, String> names = courses.findNames(List.of(1L, 3L, 999L));

        assertThat(names).containsOnly(Map.entry(1L, "Java Fundamentals"), Map.entry(3L, "React Basics"));
        assertThat(courses.findNames(List.of())).isEmpty();
    }
}
