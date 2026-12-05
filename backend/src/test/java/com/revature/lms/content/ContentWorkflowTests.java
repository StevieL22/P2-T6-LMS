package com.revature.lms.content;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.Optional;

import com.revature.lms.content.repository.CourseModuleRepository;
import com.revature.lms.content.repository.LessonRepository;
import com.revature.lms.content.repository.LessonResourceRepository;
import com.revature.lms.content.service.ContentAccess;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:lms_m3_workflow;INIT=CREATE SCHEMA IF NOT EXISTS monolith")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ContentWorkflowTests {

    private static final String COURSE = "/api/v1/courses/21/content";
    private static final RequestPostProcessor TRAINER = user("10").roles("TRAINER");
    private static final RequestPostProcessor LEARNER = user("20").roles("LEARNER");

    @Autowired MockMvc mvc;
    @Autowired CourseModuleRepository modules;
    @Autowired LessonRepository lessons;
    @Autowired LessonResourceRepository resources;

    @Test
    void trainerCreatesUpdatesReordersAndDeactivatesCurriculum() throws Exception {
        createModule("First", 1);
        createModule("Second", 2);
        createModule("Third", 3);
        long first = modules.findByCourseIdOrderByPositionAsc(21L).getFirst().getId();
        long second = modules.findByCourseIdOrderByPositionAsc(21L).get(1).getId();
        long third = modules.findByCourseIdOrderByPositionAsc(21L).getLast().getId();
        mvc.perform(delete(COURSE + "/modules/{id}", second).with(TRAINER).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(put(COURSE + "/modules/order").with(TRAINER).with(csrf()).contentType("application/json")
                .content("{\"orderedIds\":[%d,%d]}".formatted(third, first)))
                .andExpect(status().isNoContent());
        mvc.perform(put(COURSE + "/modules/{id}", first).with(TRAINER).with(csrf()).contentType("application/json")
                .content("""
                        {"title":"Renamed","description":"Overview","position":3}
                        """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Renamed"));
        mvc.perform(get(COURSE + "/editor").with(TRAINER))
                .andExpect(status().isOk()).andExpect(jsonPath("$.modules[0].id").value(third))
                .andExpect(jsonPath("$.modules[1].active").value(false));
        mvc.perform(get(COURSE).with(LEARNER))
                .andExpect(status().isOk()).andExpect(jsonPath("$.modules.length()").value(2));
    }

    @Test
    void trainerManagesLessonsAndResourceMetadata() throws Exception {
        createModule("Module", 1);
        long moduleId = modules.findByCourseIdOrderByPositionAsc(21L).getFirst().getId();
        String path = COURSE + "/modules/" + moduleId + "/lessons";
        createLesson(path, "Required", 1, true);
        createLesson(path, "Optional", 2, false);
        long required = lessons.findByModuleIdOrderByPositionAsc(moduleId).getFirst().getId();
        long optional = lessons.findByModuleIdOrderByPositionAsc(moduleId).getLast().getId();
        mvc.perform(put(path + "/order").with(TRAINER).with(csrf()).contentType("application/json")
                .content("{\"orderedIds\":[%d,%d]}".formatted(optional, required))).andExpect(status().isNoContent());
        mvc.perform(put(path + "/{id}", required).with(TRAINER).with(csrf()).contentType("application/json")
                .content("""
                        {"title":"New lesson title","content":"https://example.test/watch","lessonType":"VIDEO","position":2,"required":true}
                        """)).andExpect(status().isOk()).andExpect(jsonPath("$.lessonType").value("VIDEO"));
        String resourcePath = path + "/" + required + "/resources";
        mvc.perform(post(resourcePath).with(TRAINER).with(csrf()).contentType("application/json")
                .content("""
                        {"title":"Reference","resourceType":"LINK","resourceUrl":"https://example.test/guide","position":1}
                        """)).andExpect(status().isCreated());
        long resource = resources.findByLessonIdOrderByPositionAsc(required).getFirst().getId();
        mvc.perform(put(resourcePath + "/{id}", resource).with(TRAINER).with(csrf()).contentType("application/json")
                .content("""
                        {"title":"Guide","resourceType":"DOCUMENT","resourceUrl":"https://example.test/new","position":1}
                        """)).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Guide"));
        mvc.perform(delete(path + "/{id}", optional).with(TRAINER).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get(COURSE).with(LEARNER)).andExpect(status().isOk())
                .andExpect(jsonPath("$.modules[0].lessons.length()").value(1))
                .andExpect(jsonPath("$.modules[0].lessons[0].resources[0].title").value("Guide"));
    }

    @Test
    void learnerProgressIsIdempotentAndCountsRequiredLessons() throws Exception {
        createModule("Module", 1);
        long moduleId = modules.findByCourseIdOrderByPositionAsc(21L).getFirst().getId();
        String path = COURSE + "/modules/" + moduleId + "/lessons";
        createLesson(path, "Required", 1, true);
        createLesson(path, "Optional", 2, false);
        long lessonId = lessons.findByModuleIdOrderByPositionAsc(moduleId).getFirst().getId();
        String lessonProgress = path + "/" + lessonId + "/progress";
        mvc.perform(get(COURSE + "/progress").with(LEARNER)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lessons[0].status").value("NOT_STARTED"))
                .andExpect(jsonPath("$.contentComplete").value(false));
        mvc.perform(put(lessonProgress).with(LEARNER).with(csrf()).contentType("application/json")
                .content("{\"status\":\"IN_PROGRESS\"}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.startedAt").isNotEmpty());
        mvc.perform(put(lessonProgress).with(LEARNER).with(csrf()).contentType("application/json")
                .content("{\"status\":\"COMPLETED\"}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.completedAt").isNotEmpty());
        mvc.perform(put(lessonProgress).with(LEARNER).with(csrf()).contentType("application/json")
                .content("{\"status\":\"IN_PROGRESS\"}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get(COURSE + "/progress").with(LEARNER)).andExpect(status().isOk())
                .andExpect(jsonPath("$.requiredLessonCount").value(1))
                .andExpect(jsonPath("$.completedRequiredLessonCount").value(1))
                .andExpect(jsonPath("$.contentComplete").value(true));
        mvc.perform(get(COURSE + "/progress").with(user("30").roles("LEARNER"))).andExpect(status().isForbidden());
    }

    @Test
    void invalidRequestsAndUnauthorizedActorsAreRejected() throws Exception {
        mvc.perform(get(COURSE + "/editor").with(LEARNER)).andExpect(status().isForbidden());
        mvc.perform(get(COURSE + "/editor").with(user("11").roles("TRAINER"))).andExpect(status().isForbidden());
        mvc.perform(get(COURSE + "/editor").with(user("11").roles("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/courses/22/content").with(LEARNER)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/courses/99/content").with(LEARNER)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/courses/0/content").with(LEARNER)).andExpect(status().isBadRequest());
        mvc.perform(post(COURSE + "/modules").with(TRAINER).with(csrf()).contentType("application/json")
                .content("{\"title\":\" \",\"position\":0}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists()).andExpect(jsonPath("$.fieldErrors.position").exists());
        mvc.perform(post(COURSE + "/modules").with(TRAINER).with(csrf()).contentType("application/json")
                .content("{malformed")).andExpect(status().isBadRequest());
        createModule("Only module", 1);
        long moduleId = modules.findByCourseIdOrderByPositionAsc(21L).getFirst().getId();
        mvc.perform(put(COURSE + "/modules/order").with(TRAINER).with(csrf()).contentType("application/json")
                .content("{\"orderedIds\":[999]}")).andExpect(status().isBadRequest());
        mvc.perform(put(COURSE + "/modules/order").with(TRAINER).with(csrf()).contentType("application/json")
                .content("{\"orderedIds\":[%d,%d]}".formatted(moduleId, moduleId))).andExpect(status().isBadRequest());
        mvc.perform(post(COURSE + "/modules/{id}/lessons", moduleId).with(TRAINER).with(csrf())
                .contentType("application/json")
                .content("""
                        {"title":"Unsafe link","content":"javascript:alert(1)","lessonType":"LINK","position":1,"required":true}
                        """)).andExpect(status().isBadRequest());
        mvc.perform(delete(COURSE + "/modules/99999").with(TRAINER).with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    void handlesInactiveContentMalformedUrlsAndReorderRetries() throws Exception {
        createModule("First", 1);
        createModule("At position limit", Long.MAX_VALUE);
        long first = modules.findByCourseIdOrderByPositionAsc(21L).getFirst().getId();
        long last = modules.findByCourseIdOrderByPositionAsc(21L).getLast().getId();
        mvc.perform(get(COURSE).with(TRAINER)).andExpect(status().isOk());
        mvc.perform(put(COURSE + "/modules/order").with(TRAINER).with(csrf()).contentType("application/json")
                .content("{\"orderedIds\":[%d,%d]}".formatted(first, last))).andExpect(status().isNoContent());
        mvc.perform(put(COURSE + "/modules/order").with(TRAINER).with(csrf()).contentType("application/json")
                .content("{\"orderedIds\":[%d,%d]}".formatted(last, first))).andExpect(status().isConflict());
        String lessonPath = COURSE + "/modules/" + first + "/lessons";
        mvc.perform(post(lessonPath).with(TRAINER).with(csrf()).contentType("application/json").content("""
                {"title":"Bad URL","lessonType":"LINK","content":"https://[","position":1,"required":true}
                """)).andExpect(status().isBadRequest());
        mvc.perform(delete(COURSE + "/modules/{id}", first).with(TRAINER).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(post(lessonPath).with(TRAINER).with(csrf()).contentType("application/json").content("""
                {"title":"Hidden","lessonType":"TEXT","content":"Text","position":1,"required":true}
                """)).andExpect(status().isConflict());
    }

    private void createModule(String title, long position) throws Exception {
        mvc.perform(post(COURSE + "/modules").with(TRAINER).with(csrf()).contentType("application/json")
                .content("{\"title\":\"%s\",\"position\":%d}".formatted(title, position))).andExpect(status().isCreated());
    }

    private void createLesson(String path, String title, int position, boolean required) throws Exception {
        mvc.perform(post(path).with(TRAINER).with(csrf()).contentType("application/json")
                .content("""
                        {"title":"%s","content":"Read the lesson","lessonType":"TEXT","position":%d,"required":%b}
                        """.formatted(title, position, required))).andExpect(status().isCreated());
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixtureAccess {
        @Bean
        ContentAccess contentAccess() {
            return new ContentAccess() {
                @Override
                public Optional<Course> findCourse(long courseId) {
                    return courseId == 21 || courseId == 22
                            ? Optional.of(new Course(10, courseId == 21, true)) : Optional.empty();
                }

                @Override
                public Optional<Long> findEligibleEnrollment(long courseId, long learnerId) {
                    return learnerId == 20 ? Optional.of(55L) : Optional.empty();
                }

                @Override
                public long userId(Authentication auth) {
                    return Long.parseLong(auth.getName());
                }
            };
        }
    }
}
