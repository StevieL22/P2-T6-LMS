package com.revature.lms.content.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.revature.lms.content.service.ContentAccess;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class MonolithContentAccessTests {

    @Test
    void mapsM2CourseStatusesAndRequiresAnEligibleEnrollment() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:lms_m3_integration;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE", "sa", ""));
        jdbc.execute("CREATE SCHEMA monolith");
        jdbc.execute("CREATE TABLE monolith.course (course_id bigint, trainer_id bigint, status varchar, is_active boolean)");
        jdbc.execute("CREATE TABLE monolith.enrollment (enrollment_id bigint, course_id bigint, user_id bigint, status varchar)");
        jdbc.update("""
                INSERT INTO monolith.course VALUES
                    (1, 21, 'AVAILABLE', NULL),
                    (2, 21, 'PUBLISHED', TRUE),
                    (3, 21, 'DRAFT', TRUE),
                    (4, 21, 'ARCHIVED', TRUE),
                    (5, 21, 'AVAILABLE', FALSE)
                """);
        jdbc.update("""
                INSERT INTO monolith.enrollment VALUES
                    (10, 1, 31, 'ACTIVE'),
                    (11, 1, 32, 'COMPLETED'),
                    (12, 1, 33, 'CANCELLED')
                """);
        MonolithContentAccess access = new MonolithContentAccess(jdbc);

        assertThat(access.findCourse(1)).contains(new ContentAccess.Course(21, true, true));
        assertThat(access.findCourse(2)).contains(new ContentAccess.Course(21, true, true));
        assertThat(access.findCourse(3)).contains(new ContentAccess.Course(21, false, true));
        assertThat(access.findCourse(4)).contains(new ContentAccess.Course(21, false, false));
        assertThat(access.findCourse(5)).contains(new ContentAccess.Course(21, true, false));
        assertThat(access.findEligibleEnrollment(1, 31)).contains(10L);
        assertThat(access.findEligibleEnrollment(1, 32)).contains(11L);
        assertThat(access.findEligibleEnrollment(1, 33)).isEmpty();
    }
}
