package com.revature.lms.content.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.revature.lms.content.service.ContentAccess;
import com.revature.lms.content.service.ContentException;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

class DemoContentAccessTests {

    @Test
    void accessesOnlyDedicatedFixtureCoursesAndEligibleDemoEnrollments() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:lms_m3_demo;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE", "sa", ""));
        jdbc.execute("CREATE SCHEMA monolith");
        jdbc.execute("CREATE TABLE monolith.\"user\" (user_id bigint, email varchar, is_active boolean)");
        jdbc.execute("CREATE TABLE monolith.course (course_id bigint, trainer_id bigint, name varchar, status varchar, is_active boolean)");
        jdbc.execute("CREATE TABLE monolith.enrollment (enrollment_id bigint, course_id bigint, user_id bigint, status varchar)");
        jdbc.update("""
                INSERT INTO monolith."user" VALUES
                    (1, 'm3-trainer@example.test', true), (2, 'm3-learner@example.test', true),
                    (3, 'inactive@example.test', false), (4, 'other@example.test', true)
                """);
        jdbc.update("""
                INSERT INTO monolith.course VALUES
                    (1, 1, '[M3 DEMO] Example', 'PUBLISHED', true),
                    (2, 1, 'Undedicated course', 'PUBLISHED', true),
                    (3, 4, '[M3 DEMO] Other trainer', 'PUBLISHED', true),
                    (4, 1, '[M3 DEMO] Draft', 'DRAFT', true)
                """);
        jdbc.update("INSERT INTO monolith.enrollment VALUES (10, 1, 2, 'ACTIVE'), (11, 1, 4, 'CANCELLED')");
        DemoContentAccess access = new DemoContentAccess(jdbc);

        assertThat(access.findCourse(1)).contains(new ContentAccess.Course(1, true, true));
        assertThat(access.findCourse(2)).isEmpty();
        assertThat(access.findCourse(3)).isEmpty();
        assertThat(access.findCourse(4)).contains(new ContentAccess.Course(1, false, true));
        assertThat(access.findEligibleEnrollment(1, 2)).contains(10L);
        assertThat(access.findEligibleEnrollment(1, 4)).isEmpty();
        assertThat(access.userId(UsernamePasswordAuthenticationToken.unauthenticated("m3-learner", ""))).isEqualTo(2);
        assertThatThrownBy(() -> access.userId(UsernamePasswordAuthenticationToken.unauthenticated("inactive", "")))
                .isInstanceOf(ContentException.class);
    }

    @Test
    void refusesToStartAgainstAnOrdinaryDatabase() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject("SELECT current_database()", String.class)).thenReturn("normal");
        assertThatThrownBy(() -> new DemoContentAccess(jdbc)).isInstanceOf(IllegalStateException.class);
    }
}
