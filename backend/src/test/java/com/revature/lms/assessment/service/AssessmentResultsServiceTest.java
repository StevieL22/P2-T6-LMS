package com.revature.lms.assessment.service;

import com.revature.lms.assessment.domain.Assessment;
import com.revature.lms.assessment.domain.Attempt;
import com.revature.lms.assessment.dto.AssessmentDtos.AssessmentAttemptResponse;
import com.revature.lms.assessment.repository.AssessmentRepository;
import com.revature.lms.assessment.repository.AttemptRepository;
import com.revature.lms.common.exception.M4Exception;
import com.revature.lms.course.domain.Course;
import com.revature.lms.course.repository.CourseRepository;
import com.revature.lms.identity.domain.entity.User;
import com.revature.lms.identity.domain.enums.RoleName;
import com.revature.lms.identity.repository.UserRepository;
import com.revature.lms.identity.security.LmsUserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssessmentResultsServiceTest {

    @Mock private AssessmentRepository assessments;
    @Mock private AttemptRepository attempts;
    @Mock private CourseRepository courses;
    @Mock private UserRepository users;

    private AssessmentResultsService service;

    private static final LmsUserPrincipal OWNER = new LmsUserPrincipal(11L, "joe@example.test", RoleName.TRAINER);

    @BeforeEach
    void setUp() {
        service = new AssessmentResultsService(assessments, attempts, courses, users);
        Assessment assessment = new Assessment(7L, "Quiz", null, 70, null, null, 11L);
        Course course = new Course(7L, 11L, "Course", "Description", null, null);
        lenient().when(assessments.findById(3L)).thenReturn(Optional.of(assessment));
        lenient().when(courses.findById(7L)).thenReturn(Optional.of(course));
    }

    @Test
    void courseTrainerSeesEveryAttemptWithTheLearnersName() {
        Attempt first = attempt(51L, 22L, 1, 1, 25, false);
        Attempt second = attempt(52L, 22L, 2, 4, 100, true);
        Attempt unknownLearner = attempt(53L, 99L, 1, 2, 50, false);
        when(attempts.findByAssessmentIdOrderBySubmittedAtDescIdDesc(3L))
                .thenReturn(List.of(second, first, unknownLearner));
        User stephen = mock(User.class);
        when(stephen.getUserId()).thenReturn(22L);
        when(stephen.getFirstName()).thenReturn("Stephen");
        when(stephen.getLastName()).thenReturn("Smith");
        when(stephen.getEmail()).thenReturn("stephen@example.test");
        when(users.findAllById(anyList())).thenReturn(List.of(stephen));

        List<AssessmentAttemptResponse> result = service.attemptsForAssessment(3L, OWNER);

        assertEquals(3, result.size());
        assertEquals(52L, result.get(0).attemptId());
        assertEquals("Stephen Smith", result.get(0).learnerName());
        assertEquals("stephen@example.test", result.get(0).learnerEmail());
        assertEquals(100.0, result.get(0).scorePercent());
        assertEquals(2, result.get(0).attemptNumber());
        assertNull(result.get(2).learnerName());
    }

    @Test
    void adminCanViewResults() {
        when(attempts.findByAssessmentIdOrderBySubmittedAtDescIdDesc(3L)).thenReturn(List.of());
        when(users.findAllById(anyList())).thenReturn(List.of());

        assertEquals(0, service.attemptsForAssessment(3L,
                new LmsUserPrincipal(1L, "admin@example.test", RoleName.ADMIN)).size());
    }

    @Test
    void otherTrainersAndLearnersAreForbidden() {
        M4Exception otherTrainer = assertThrows(M4Exception.class, () -> service.attemptsForAssessment(3L,
                new LmsUserPrincipal(12L, "other@example.test", RoleName.TRAINER)));
        assertEquals("NOT_COURSE_OWNER", otherTrainer.getCode());

        M4Exception learner = assertThrows(M4Exception.class, () -> service.attemptsForAssessment(3L,
                new LmsUserPrincipal(22L, "stephen@example.test", RoleName.LEARNER)));
        assertEquals("NOT_COURSE_OWNER", learner.getCode());
    }

    @Test
    void unknownAssessmentIsNotFound() {
        when(assessments.findById(404L)).thenReturn(Optional.empty());

        M4Exception exception = assertThrows(M4Exception.class, () -> service.attemptsForAssessment(404L, OWNER));
        assertEquals("ASSESSMENT_NOT_FOUND", exception.getCode());
    }

    private static Attempt attempt(Long id, Long userId, int number, long score, int percent, boolean passed) {
        Attempt attempt = mock(Attempt.class);
        lenient().when(attempt.getId()).thenReturn(id);
        lenient().when(attempt.getAssessmentId()).thenReturn(3L);
        lenient().when(attempt.getUserId()).thenReturn(userId);
        lenient().when(attempt.getAttemptNumber()).thenReturn(number);
        lenient().when(attempt.getScore()).thenReturn(score);
        lenient().when(attempt.getMaxScore()).thenReturn(4L);
        lenient().when(attempt.getScorePercent()).thenReturn(BigDecimal.valueOf(percent));
        lenient().when(attempt.isPassed()).thenReturn(passed);
        lenient().when(attempt.getSubmittedAt()).thenReturn(OffsetDateTime.parse("2026-12-07T19:57:00Z"));
        return attempt;
    }
}
