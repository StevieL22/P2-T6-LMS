package com.revature.lms.enrolment.service;

import com.revature.lms.common.exception.M4Exception;
import com.revature.lms.course.domain.Course;
import com.revature.lms.course.domain.CourseStatus;
import com.revature.lms.course.repository.CourseRepository;
import com.revature.lms.enrolment.domain.Enrolment;
import com.revature.lms.enrolment.domain.EnrolmentStatus;
import com.revature.lms.enrolment.dto.EnrolmentResponse;
import com.revature.lms.enrolment.repository.EnrolmentRepository;
import com.revature.lms.identity.domain.enums.RoleName;
import com.revature.lms.identity.security.LmsUserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageImpl;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EnrolmentServiceTest {

    @Mock private EnrolmentRepository enrolments;
    @Mock private CourseRepository courses;
    @Mock private JdbcTemplate jdbc;
    @Mock private ApplicationEventPublisher events;

    private EnrolmentService service;
    private Enrolment enrolment;
    private Course course;

    @BeforeEach
    void setUp() {
        service = new EnrolmentService(enrolments, courses, jdbc, events);
        enrolment = new Enrolment(31L, 7L, 31L);
        course = new Course(7L, 21L, "Course", "Description", null, CourseStatus.AVAILABLE);
        lenient().when(enrolments.findById(51L)).thenReturn(Optional.of(enrolment));
    }

    @Test
    void owningTrainerCanReadCourseEnrolment() {
        when(courses.findById(7L)).thenReturn(Optional.of(course));

        EnrolmentResponse result = service.getEnrolment(51L,
                new LmsUserPrincipal(21L, "trainer@example.test", RoleName.TRAINER));

        assertEquals("Course", result.courseTitle());
        assertEquals("Description", result.courseDescription());
        assertEquals(CourseStatus.AVAILABLE, result.courseStatus());
        verify(courses).findById(7L);
    }

    @Test
    void trainerCannotReadAnotherTrainersCourseEnrolment() {
        when(courses.findById(7L)).thenReturn(Optional.of(course));

        M4Exception exception = assertThrows(M4Exception.class,
                () -> service.getEnrolment(51L,
                        new LmsUserPrincipal(22L, "other@example.test", RoleName.TRAINER)));

        assertEquals("NOT_COURSE_OWNER", exception.getCode());
    }

    @Test
    void learnerCanEnrolInAnAvailableCourse() {
        course.setActive(true);
        when(courses.findById(7L)).thenReturn(Optional.of(course));
        when(enrolments.findByUserIdAndCourseId(31L, 7L)).thenReturn(Optional.empty());
        when(enrolments.saveAndFlush(any(Enrolment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        EnrolmentResponse result = service.enrol(7L,
                new LmsUserPrincipal(31L, "learner@example.test", RoleName.LEARNER));

        assertEquals("Course", result.courseTitle());
        assertEquals(EnrolmentStatus.ACTIVE, result.status());
        verify(events).publishEvent(any(Object.class));
    }

    @Test
    void cannotEnrolInAnUnavailableCourse() {
        Course unavailable = new Course(7L, 21L, "Course", "Description", null, CourseStatus.DRAFT);
        when(courses.findById(7L)).thenReturn(Optional.of(unavailable));

        M4Exception exception = assertThrows(M4Exception.class,
                () -> service.enrol(7L, new LmsUserPrincipal(31L, "learner@example.test", RoleName.LEARNER)));

        assertEquals("COURSE_NOT_PUBLISHED", exception.getCode());
        verify(enrolments, never()).saveAndFlush(any(Enrolment.class));
    }

    @Test
    void doesNotAllowDuplicateEnrolments() {
        when(courses.findById(7L)).thenReturn(Optional.of(course));
        when(enrolments.findByUserIdAndCourseId(31L, 7L)).thenReturn(Optional.of(enrolment));

        M4Exception exception = assertThrows(M4Exception.class,
                () -> service.enrol(7L, new LmsUserPrincipal(31L, "learner@example.test", RoleName.LEARNER)));

        assertEquals("ENROLMENT_DUPLICATE", exception.getCode());
        verify(enrolments, never()).saveAndFlush(any(Enrolment.class));
    }

    @Test
    void learnerCanListEnrolmentsWithCourseDetails() {
        when(enrolments.findByUserIdOrderByEnrolledAtDescIdDesc(eq(31L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(enrolment)));
        when(courses.findById(7L)).thenReturn(Optional.of(course));

        var result = service.myEnrolments(
                new LmsUserPrincipal(31L, "learner@example.test", RoleName.LEARNER), 0, 20);

        assertEquals(1, result.content().size());
        assertEquals("Course", result.content().get(0).courseTitle());
        assertEquals(1, result.totalElements());
    }

    @Test
    void trainerCanListEnrolmentsForTheirCourse() {
        when(courses.findById(7L)).thenReturn(Optional.of(course));
        when(enrolments.findByCourseIdOrderByEnrolledAtDescIdDesc(eq(7L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(enrolment)));

        var result = service.courseEnrolments(7L,
                new LmsUserPrincipal(21L, "trainer@example.test", RoleName.TRAINER), 0, 20);

        assertEquals(1, result.content().size());
        assertEquals("Course", result.content().get(0).courseTitle());
    }

    @Test
    void trainerCannotListEnrolmentsForAnotherTrainersCourse() {
        when(courses.findById(7L)).thenReturn(Optional.of(course));

        M4Exception exception = assertThrows(M4Exception.class,
                () -> service.courseEnrolments(7L,
                        new LmsUserPrincipal(22L, "other@example.test", RoleName.TRAINER), 0, 20));

        assertEquals("NOT_COURSE_OWNER", exception.getCode());
    }

    @Test
    void marksEnrolmentCompleteWhenRequiredLessonsAreDone() {
        when(enrolments.findByCourseIdAndStatus(7L, EnrolmentStatus.ACTIVE)).thenReturn(List.of(enrolment));
        when(jdbc.queryForObject(any(String.class), eq(Integer.class), any(Object[].class)))
                .thenReturn(0);
        when(courses.findById(7L)).thenReturn(Optional.of(course));

        service.completeActiveForCourse(7L);

        assertEquals(EnrolmentStatus.COMPLETED, enrolment.getStatus());
        verify(enrolments).saveAndFlush(enrolment);
        verify(events).publishEvent(any(Object.class));
    }
}
