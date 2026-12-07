package com.revature.lms.enrolment.service;

import com.revature.lms.common.dto.M4PageResponse;
import com.revature.lms.common.exception.M4Exception;
import com.revature.lms.course.domain.Course;
import com.revature.lms.course.domain.CourseStatus;
import com.revature.lms.course.repository.CourseRepository;
import com.revature.lms.enrolment.domain.Enrolment;
import com.revature.lms.enrolment.domain.EnrolmentStatus;
import com.revature.lms.enrolment.dto.EnrolmentResponse;
import com.revature.lms.enrolment.event.CourseCompletedEvent;
import com.revature.lms.enrolment.event.EnrolmentCreatedEvent;
import com.revature.lms.enrolment.repository.EnrolmentRepository;
import com.revature.lms.identity.security.LmsUserPrincipal;
import com.revature.lms.identity.domain.enums.RoleName;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Service
public class EnrolmentService {

    private final EnrolmentRepository enrolments;
    private final CourseRepository courses;
    private final JdbcTemplate jdbc;
    private final ApplicationEventPublisher events;

    public EnrolmentService(EnrolmentRepository enrolments, CourseRepository courses,
                            JdbcTemplate jdbc, ApplicationEventPublisher events) {
        this.enrolments = enrolments;
        this.courses = courses;
        this.jdbc = jdbc;
        this.events = events;
    }

    @Transactional
    public EnrolmentResponse enrol(Long courseId, LmsUserPrincipal learner) {
        Course course = courses.findById(courseId)
                .orElseThrow(() -> M4Exception.notFound("COURSE_NOT_FOUND", "Course not found."));
        if (course.getStatus() != CourseStatus.AVAILABLE || Boolean.FALSE.equals(course.getActive())) {
            throw M4Exception.conflict("COURSE_NOT_PUBLISHED", "This course is not open for enrolment.");
        }
        if (enrolments.findByUserIdAndCourseId(learner.userId(), courseId).isPresent()) {
            throw M4Exception.conflict("ENROLMENT_DUPLICATE", "You are already enrolled in this course.");
        }

        Enrolment enrolment;
        try {
            enrolment = enrolments.saveAndFlush(new Enrolment(learner.userId(), courseId, learner.userId()));
        } catch (DataIntegrityViolationException exception) {
            throw M4Exception.conflict("ENROLMENT_DUPLICATE", "You are already enrolled in this course.");
        }

        completeIfRequiredLessonsDone(enrolment);
        events.publishEvent(new EnrolmentCreatedEvent(enrolment.getId(), learner.userId(), course.getTrainerId(),
                courseId, course.getCourseName()));
        return EnrolmentResponse.from(enrolment, course);
    }

    @Transactional(readOnly = true)
    public M4PageResponse<EnrolmentResponse> myEnrolments(LmsUserPrincipal learner, int page, int size) {
        Page<Enrolment> result = enrolments.findByUserIdOrderByEnrolledAtDescIdDesc(learner.userId(),
                PageRequest.of(page, size));
        return M4PageResponse.from(result, row -> response(row, row.getCourseId()));
    }

    @Transactional(readOnly = true)
    public EnrolmentResponse getEnrolment(Long enrolmentId, LmsUserPrincipal actor) {
        Enrolment enrolment = enrolments.findById(enrolmentId)
                .orElseThrow(() -> M4Exception.notFound("ENROLMENT_NOT_FOUND", "Enrolment not found."));
        Course course = courses.findById(enrolment.getCourseId())
                .orElseThrow(() -> M4Exception.notFound("COURSE_NOT_FOUND", "Course not found."));
        if (actor.role() == RoleName.LEARNER && !enrolment.getUserId().equals(actor.userId())) {
            throw M4Exception.forbidden("NOT_ENROLMENT_OWNER", "You can only view your own enrolments.");
        }
        if (actor.role() == RoleName.TRAINER && !course.getTrainerId().equals(actor.userId())) {
            throw M4Exception.forbidden("NOT_COURSE_OWNER", "You can only view enrolments for your own courses.");
        }
        return EnrolmentResponse.from(enrolment, course);
    }

    @Transactional(readOnly = true)
    public M4PageResponse<EnrolmentResponse> courseEnrolments(Long courseId, LmsUserPrincipal actor,
                                                               int page, int size) {
        Course course = courses.findById(courseId)
                .orElseThrow(() -> M4Exception.notFound("COURSE_NOT_FOUND", "Course not found."));
        if (actor.role().name().equals("TRAINER") && !course.getTrainerId().equals(actor.userId())) {
            throw M4Exception.forbidden("NOT_COURSE_OWNER", "You can only view enrolments for your own courses.");
        }
        Page<Enrolment> result = enrolments.findByCourseIdOrderByEnrolledAtDescIdDesc(courseId,
                PageRequest.of(page, size));
        return M4PageResponse.from(result, row -> EnrolmentResponse.from(row, course));
    }

    @Transactional
    public void completeForProgressChange(Long enrolmentId) {
        enrolments.findById(enrolmentId).ifPresent(this::completeIfRequiredLessonsDone);
    }

    @Transactional
    public void completeActiveForCourse(Long courseId) {
        for (Enrolment enrolment : enrolments.findByCourseIdAndStatus(courseId, EnrolmentStatus.ACTIVE)) {
            completeIfRequiredLessonsDone(enrolment);
        }
    }

    private void completeIfRequiredLessonsDone(Enrolment enrolment) {
        if (enrolment.getStatus() != EnrolmentStatus.ACTIVE) {
            return;
        }
        Integer requiredCount = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM monolith.lesson l
                JOIN monolith.course_module m ON m.module_id = l.module_id
                WHERE m.course_id = ?
                  AND m.is_active = TRUE
                  AND l.is_active = TRUE
                  AND l.is_required = TRUE
                """, Integer.class, enrolment.getCourseId());
        Integer completedCount = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM monolith.lesson l
                JOIN monolith.course_module m ON m.module_id = l.module_id
                JOIN monolith.lesson_progress p
                  ON p.lesson_id = l.lesson_id
                 AND p.enrollment_id = ?
                 AND p.status = 'COMPLETED'
                WHERE m.course_id = ?
                  AND m.is_active = TRUE
                  AND l.is_active = TRUE
                  AND l.is_required = TRUE
                """, Integer.class, enrolment.getId(), enrolment.getCourseId());
        if (requiredCount == null || completedCount == null || !requiredCount.equals(completedCount)) {
            return;
        }

        OffsetDateTime completedAt = OffsetDateTime.now(ZoneOffset.UTC);
        enrolment.setStatus(EnrolmentStatus.COMPLETED);
        enrolment.setCompletedAt(completedAt);
        enrolments.saveAndFlush(enrolment);
        String title = courses.findById(enrolment.getCourseId())
                .map(Course::getCourseName)
                .orElse("your course");
        events.publishEvent(new CourseCompletedEvent(enrolment.getUserId(), enrolment.getCourseId(), title));
    }

    private EnrolmentResponse response(Enrolment enrolment, Long courseId) {
        Course course = courses.findById(courseId)
                .orElseThrow(() -> M4Exception.notFound("COURSE_NOT_FOUND", "Course not found."));
        return EnrolmentResponse.from(enrolment, course);
    }
}
