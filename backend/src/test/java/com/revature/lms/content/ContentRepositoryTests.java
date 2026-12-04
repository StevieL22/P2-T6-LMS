package com.revature.lms.content;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import com.revature.lms.content.domain.CourseModule;
import com.revature.lms.content.domain.Lesson;
import com.revature.lms.content.domain.LessonProgress;
import com.revature.lms.content.domain.LessonProgressStatus;
import com.revature.lms.content.domain.LessonResource;
import com.revature.lms.content.domain.LessonType;
import com.revature.lms.content.domain.ResourceType;
import com.revature.lms.content.repository.CourseModuleRepository;
import com.revature.lms.content.repository.LessonProgressRepository;
import com.revature.lms.content.repository.LessonRepository;
import com.revature.lms.content.repository.LessonResourceRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;

// Give this test slice its own in-memory database and create the mapped schema before table DDL runs.
@DataJpaTest(properties = "spring.datasource.url=jdbc:h2:mem:lms_m3_test;INIT=CREATE SCHEMA IF NOT EXISTS monolith")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class ContentRepositoryTests {

    @Autowired
    private CourseModuleRepository modules;

    @Autowired
    private LessonRepository lessons;

    @Autowired
    private LessonResourceRepository resources;

    @Autowired
    private LessonProgressRepository progress;

    @Autowired
    private EntityManager entityManager;

    @Test
    void modulesAreFilteredByCourseAndActiveFlagAndSortedByPosition() {
        CourseModule last = modules.save(new CourseModule(10L, "Last", null, 3L));
        CourseModule inactive = new CourseModule(10L, "Inactive", null, 2L);
        inactive.setActive(false);
        modules.save(inactive);
        CourseModule first = modules.save(new CourseModule(10L, "First", null, 1L));
        modules.saveAndFlush(new CourseModule(20L, "Other course", null, 1L));
        entityManager.clear();

        assertThat(modules.findByCourseIdAndActiveTrueOrderByPositionAsc(10L))
                .extracting(CourseModule::getId).containsExactly(first.getId(), last.getId());
        assertThat(modules.findByCourseIdOrderByPositionAsc(10L))
                .extracting(CourseModule::getId).containsExactly(first.getId(), inactive.getId(), last.getId());
        assertThat(modules.findByIdAndCourseId(first.getId(), 20L)).isEmpty();
        assertThat(modules.findByIdAndCourseId(first.getId(), 10L)).hasValueSatisfying(module -> {
            assertThat(module.getCreatedAt()).isNotNull();
            assertThat(module.getUpdatedAt()).isNotNull();
        });
        assertThat(first.getCreatedAt()).isNotNull();
        assertThat(first.getUpdatedAt()).isNotNull();
    }

    @Test
    void lessonsAreOrderedAndOnlyActiveRequiredLessonsCount() {
        CourseModule module = modules.save(new CourseModule(10L, "Module", null, 1L));
        CourseModule otherModule = modules.save(new CourseModule(10L, "Other module", null, 2L));
        Lesson optional = lessons.save(new Lesson(module.getId(), "Optional", null, LessonType.LINK, 3L, false));
        Lesson inactive = new Lesson(module.getId(), "Inactive", null, LessonType.TEXT, 2L, true);
        inactive.setActive(false);
        lessons.save(inactive);
        Lesson required = lessons.save(new Lesson(module.getId(), "Required", "Video link", LessonType.VIDEO, 1L, true));
        lessons.saveAndFlush(new Lesson(otherModule.getId(), "Elsewhere", null, LessonType.TEXT, 1L, true));
        entityManager.clear();

        assertThat(lessons.findByModuleIdAndActiveTrueOrderByPositionAsc(module.getId()))
                .extracting(Lesson::getId).containsExactly(required.getId(), optional.getId());
        assertThat(lessons.findByModuleIdOrderByPositionAsc(module.getId()))
                .extracting(Lesson::getId).containsExactly(required.getId(), inactive.getId(), optional.getId());
        assertThat(lessons.findByModuleIdInAndActiveTrueAndRequiredTrue(List.of(module.getId())))
                .singleElement().satisfies(lesson -> {
                    assertThat(lesson.getId()).isEqualTo(required.getId());
                    assertThat(lesson.getLessonType()).isEqualTo(LessonType.VIDEO);
                });
        assertThat(lessons.findByIdAndModuleId(required.getId(), otherModule.getId())).isEmpty();
    }

    @Test
    void resourcesAreScopedToTheirLessonAndSorted() {
        resources.save(new LessonResource(1L, "Video", ResourceType.VIDEO, "https://example.com/video", 2L));
        LessonResource first = resources.save(new LessonResource(1L, "Guide", ResourceType.DOCUMENT,
                "https://example.com/guide", 1L));
        resources.saveAndFlush(new LessonResource(2L, "Other", ResourceType.LINK, "https://example.com", 1L));
        entityManager.clear();

        assertThat(resources.findByLessonIdOrderByPositionAsc(1L))
                .extracting(LessonResource::getTitle).containsExactly("Guide", "Video");
        assertThat(resources.findByIdAndLessonId(first.getId(), 2L)).isEmpty();
    }

    @Test
    void progressLookupRequiresBothEnrollmentAndLesson() {
        Instant startedAt = Instant.parse("2026-12-03T12:00:00Z");
        Instant completedAt = startedAt.plusSeconds(60);
        LessonProgress completed = progress.save(new LessonProgress(
                1L, 1L, LessonProgressStatus.COMPLETED, startedAt, completedAt));
        progress.saveAndFlush(new LessonProgress(2L, 1L, LessonProgressStatus.IN_PROGRESS, startedAt, null));
        entityManager.clear();

        assertThat(progress.findByEnrollmentIdAndLessonId(1L, 1L)).hasValueSatisfying(row -> {
            assertThat(row.getId()).isEqualTo(completed.getId());
            assertThat(row.getStatus()).isEqualTo(LessonProgressStatus.COMPLETED);
            assertThat(row.getStartedAt()).isEqualTo(startedAt);
            assertThat(row.getCompletedAt()).isEqualTo(completedAt);
        });
        assertThat(progress.findByEnrollmentIdAndLessonId(1L, 2L)).isEmpty();
        assertThat(progress.findByEnrollmentId(2L))
                .extracting(LessonProgress::getStatus).containsExactly(LessonProgressStatus.IN_PROGRESS);
    }
}
