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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The course trainer's (or an admin's) view of every learner's attempts at one assessment. */
@Service
public class AssessmentResultsService {

    private final AssessmentRepository assessments;
    private final AttemptRepository attempts;
    private final CourseRepository courses;
    private final UserRepository users;

    public AssessmentResultsService(AssessmentRepository assessments, AttemptRepository attempts,
                                    CourseRepository courses, UserRepository users) {
        this.assessments = assessments;
        this.attempts = attempts;
        this.courses = courses;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<AssessmentAttemptResponse> attemptsForAssessment(Long assessmentId, LmsUserPrincipal actor) {
        Assessment assessment = assessments.findById(assessmentId)
                .orElseThrow(() -> M4Exception.notFound("ASSESSMENT_NOT_FOUND", "Assessment not found."));
        Course course = courses.findById(assessment.getCourseId())
                .orElseThrow(() -> M4Exception.notFound("COURSE_NOT_FOUND", "Course not found."));
        boolean admin = actor.role() == RoleName.ADMIN;
        boolean owner = actor.role() == RoleName.TRAINER && course.getTrainerId().equals(actor.userId());
        if (!admin && !owner) {
            throw M4Exception.forbidden("NOT_COURSE_OWNER", "Only the course's trainer or an admin can view quiz results.");
        }

        List<Attempt> list = attempts.findByAssessmentIdOrderBySubmittedAtDescIdDesc(assessmentId);
        Map<Long, User> learners = users.findAllById(list.stream().map(Attempt::getUserId).distinct().toList())
                .stream().collect(Collectors.toMap(User::getUserId, Function.identity()));

        return list.stream().map(attempt -> {
            User learner = learners.get(attempt.getUserId());
            return new AssessmentAttemptResponse(attempt.getId(), attempt.getAssessmentId(), attempt.getUserId(),
                    learner == null ? null : (learner.getFirstName() + " " + learner.getLastName()).trim(),
                    learner == null ? null : learner.getEmail(),
                    attempt.getAttemptNumber(), Math.toIntExact(attempt.getScore()),
                    Math.toIntExact(attempt.getMaxScore()), attempt.getScorePercent().doubleValue(),
                    attempt.isPassed(), attempt.getSubmittedAt());
        }).toList();
    }
}
