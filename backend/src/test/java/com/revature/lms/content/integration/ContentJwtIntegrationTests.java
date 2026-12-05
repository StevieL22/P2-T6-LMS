package com.revature.lms.content.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.revature.lms.course.domain.Course;
import com.revature.lms.course.domain.CourseStatus;
import com.revature.lms.course.repository.CourseRepository;
import com.revature.lms.content.domain.CourseModule;
import com.revature.lms.content.domain.Lesson;
import com.revature.lms.content.domain.LessonType;
import com.revature.lms.content.repository.CourseModuleRepository;
import com.revature.lms.content.repository.LessonRepository;
import com.revature.lms.identity.application.service.UserRoleService;
import com.revature.lms.identity.domain.entity.AppRole;
import com.revature.lms.identity.domain.entity.User;
import com.revature.lms.identity.domain.enums.RoleName;
import com.revature.lms.identity.repository.AppRoleRepository;
import com.revature.lms.identity.repository.UserRepository;
import com.revature.lms.identity.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:m3_jwt_regression;MODE=PostgreSQL;INIT=CREATE SCHEMA IF NOT EXISTS monolith",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "spring.sql.init.mode=never",
        "app.security.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@AutoConfigureMockMvc
@ActiveProfiles("m3-jwt-regression")
@Transactional
// The integrated adapter reads this M4 table directly. Hibernate has no enrollment entity on develop.
@Sql(statements = "CREATE TABLE monolith.enrollment (enrollment_id BIGINT PRIMARY KEY, "
        + "course_id BIGINT NOT NULL, user_id BIGINT NOT NULL, status VARCHAR NOT NULL)",
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class ContentJwtIntegrationTests {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;
    @Autowired UserRepository users;
    @Autowired AppRoleRepository roles;
    @Autowired UserRoleService userRoles;
    @Autowired CourseRepository courses;
    @Autowired CourseModuleRepository modules;
    @Autowired LessonRepository lessons;
    @Autowired JdbcTemplate jdbc;

    private String ownerToken;
    private String otherTrainerToken;
    private String enrolledToken;
    private String unenrolledToken;
    private String content;
    private String lessonProgress;

    @BeforeEach
    void prepareCourse() {
        roles.save(new AppRole(RoleName.TRAINER));
        roles.save(new AppRole(RoleName.LEARNER));
        User owner = account("owner", RoleName.TRAINER);
        User otherTrainer = account("other-trainer", RoleName.TRAINER);
        User enrolled = account("enrolled", RoleName.LEARNER);
        User unenrolled = account("unenrolled", RoleName.LEARNER);

        Course course = new Course(null, owner.getUserId(), "M3 JWT regression", null, null, CourseStatus.AVAILABLE);
        course.setActive(true);
        long courseId = courses.saveAndFlush(course).getCourseId();
        var module = modules.saveAndFlush(new CourseModule(courseId, "Introduction", null, 1L));
        var lesson = lessons.saveAndFlush(new Lesson(module.getId(), "First lesson", "Lesson text",
                LessonType.TEXT, 1L, true));
        jdbc.update("INSERT INTO monolith.enrollment VALUES (?, ?, ?, ?)",
                101L, courseId, enrolled.getUserId(), "ACTIVE");

        ownerToken = bearer(owner, RoleName.TRAINER);
        otherTrainerToken = bearer(otherTrainer, RoleName.TRAINER);
        enrolledToken = bearer(enrolled, RoleName.LEARNER);
        unenrolledToken = bearer(unenrolled, RoleName.LEARNER);
        content = "/api/v1/courses/" + courseId + "/content";
        lessonProgress = content + "/modules/" + module.getId() + "/lessons/" + lesson.getId() + "/progress";
    }

    @Test
    void owningTrainerCanOpenEditor() throws Exception {
        mvc.perform(get(content + "/editor").header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modules[0].title").value("Introduction"));
    }

    @Test
    void nonOwningTrainerCannotOpenEditor() throws Exception {
        mvc.perform(get(content + "/editor").header(HttpHeaders.AUTHORIZATION, otherTrainerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have access to this course."));
    }

    @Test
    void enrolledLearnerCanReadContent() throws Exception {
        mvc.perform(get(content).header(HttpHeaders.AUTHORIZATION, enrolledToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modules[0].lessons[0].title").value("First lesson"));
    }

    @Test
    void unenrolledLearnerCannotReadContentOrProgress() throws Exception {
        mvc.perform(get(content).header(HttpHeaders.AUTHORIZATION, unenrolledToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have access to this course."));
        mvc.perform(get(content + "/progress").header(HttpHeaders.AUTHORIZATION, unenrolledToken))
                .andExpect(status().isForbidden());
        mvc.perform(put(lessonProgress).header(HttpHeaders.AUTHORIZATION, unenrolledToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mvc.perform(get(content + "/editor")).andExpect(status().isUnauthorized());
        mvc.perform(get(content)).andExpect(status().isUnauthorized());
    }

    @Test
    void enrolledLearnerCanWriteAndReadProgress() throws Exception {
        mvc.perform(put(lessonProgress).header(HttpHeaders.AUTHORIZATION, enrolledToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get(content + "/progress").header(HttpHeaders.AUTHORIZATION, enrolledToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedRequiredLessonCount").value(1))
                .andExpect(jsonPath("$.contentComplete").value(true));
    }

    private User account(String name, RoleName role) {
        User user = users.saveAndFlush(new User(name + "@example.test", "unused-test-hash", name, "Fixture", null));
        userRoles.assignRole(user.getUserId(), role);
        return user;
    }

    // Send a real signed JWT through the filter chain instead of injecting a mock principal.
    private String bearer(User user, RoleName role) {
        return "Bearer " + jwtService.generateToken(user.getUserId(), user.getEmail(), role);
    }
}
