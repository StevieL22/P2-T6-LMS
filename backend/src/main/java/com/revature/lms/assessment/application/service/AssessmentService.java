package com.revature.lms.assessment.application.service;

import com.revature.lms.assessment.application.dto.AssessmentResponse;
import com.revature.lms.assessment.application.dto.AssessmentSummaryResponse;
import com.revature.lms.assessment.application.dto.CreateAssessmentRequest;
import com.revature.lms.assessment.application.dto.OptionRequest;
import com.revature.lms.assessment.application.dto.QuestionRequest;
import com.revature.lms.assessment.application.mapper.AssessmentMapper;
import com.revature.lms.assessment.application.service.CourseGateway.CourseSummary;
import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.enums.AssessmentStatus;
import com.revature.lms.assessment.domain.enums.QuestionType;
import com.revature.lms.assessment.exception.AssessmentAccessDeniedException;
import com.revature.lms.assessment.exception.AssessmentNotFoundException;
import com.revature.lms.assessment.exception.CourseNotFoundException;
import com.revature.lms.assessment.exception.InvalidQuestionException;
import com.revature.lms.assessment.exception.InvalidStatusTransitionException;
import com.revature.lms.assessment.repository.AssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Business rules for quizzes: create, publish, list and view.
 *
 * Who may do what:
 * - Manage (create, publish, see correct answers): the course's own trainer, or an admin.
 * - Read: learners with an ACTIVE enrolment, and only PUBLISHED quizzes, never the correct answers.
 */
@Service
public class AssessmentService {

    private final AssessmentRepository assessmentRepository;
    private final CourseGateway courseGateway;
    private final LearnerEnrollmentGateway enrollmentGateway;
    private final AssessmentMapper mapper;

    public AssessmentService(AssessmentRepository assessmentRepository,
                             CourseGateway courseGateway,
                             LearnerEnrollmentGateway enrollmentGateway,
                             AssessmentMapper mapper) {
        this.assessmentRepository = assessmentRepository;
        this.courseGateway = courseGateway;
        this.enrollmentGateway = enrollmentGateway;
        this.mapper = mapper;
    }

    /** Creates a DRAFT quiz with all its questions and options in one transaction. */
    @Transactional
    public AssessmentResponse create(Long courseId, CreateAssessmentRequest request, CurrentUser actor) {
        CourseSummary course = requireCourse(courseId);
        requireCanManage(course, actor);
        validateQuestions(request.questions());

        Assessment assessment = mapper.toNewAssessment(courseId, request);
        assessment.setCreatedBy(actor.userId());
        assessment.setUpdatedBy(actor.userId());

        return mapper.toResponse(assessmentRepository.save(assessment), true);
    }

    /**
     * DRAFT -> PUBLISHED. No explicit save() is needed: inside a @Transactional method, JPA notices
     * the changed fields on a loaded entity and writes them at commit ("dirty checking").
     */
    @Transactional
    public AssessmentResponse publish(Long assessmentId, CurrentUser actor) {
        Assessment assessment = requireAssessment(assessmentId);
        requireCanManage(requireCourse(assessment.getCourseId()), actor);

        if (assessment.getStatus() != AssessmentStatus.DRAFT) {
            throw new InvalidStatusTransitionException(
                    "Only a DRAFT assessment can be published; this one is " + assessment.getStatus() + ".");
        }
        if (assessment.getQuestions().isEmpty()) {
            throw new InvalidStatusTransitionException("An assessment needs at least one question to be published.");
        }

        assessment.setStatus(AssessmentStatus.PUBLISHED);
        assessment.setPublishedAt(OffsetDateTime.now());
        assessment.setUpdatedBy(actor.userId());
        return mapper.toResponse(assessment, true);
    }

    /** A course's quizzes: everything for its trainer/admins, only PUBLISHED ones for enrolled learners. */
    @Transactional(readOnly = true)
    public List<AssessmentSummaryResponse> listForCourse(Long courseId, CurrentUser actor) {
        CourseSummary course = requireCourse(courseId);

        List<Assessment> assessments;
        if (actor.isLearner()) {
            requireEnrolled(actor, courseId);
            assessments = assessmentRepository.findByCourseIdAndStatusAndActiveTrueOrderByIdAsc(
                    courseId, AssessmentStatus.PUBLISHED);
        } else {
            requireCanManage(course, actor);
            assessments = assessmentRepository.findByCourseIdAndActiveTrueOrderByIdAsc(courseId);
        }
        return assessments.stream().map(mapper::toSummary).toList();
    }

    /**
     * One quiz with its questions. Learners get it without the correct answers, and a learner asking
     * for a quiz that isn't PUBLISHED gets 404 (not 403), so they can't even tell a draft exists.
     */
    @Transactional(readOnly = true)
    public AssessmentResponse getById(Long assessmentId, CurrentUser actor) {
        Assessment assessment = requireAssessment(assessmentId);
        CourseSummary course = requireCourse(assessment.getCourseId());

        if (actor.isLearner()) {
            requireEnrolled(actor, course.id());
            if (assessment.getStatus() != AssessmentStatus.PUBLISHED) {
                throw new AssessmentNotFoundException(assessmentId);
            }
            return mapper.toResponse(assessment, false);
        }

        requireCanManage(course, actor);
        return mapper.toResponse(assessment, true);
    }

    // ------------------------------------------------------------------ rule helpers

    private Assessment requireAssessment(Long assessmentId) {
        return assessmentRepository.findByIdAndActiveTrue(assessmentId)
                .orElseThrow(() -> new AssessmentNotFoundException(assessmentId));
    }

    private CourseSummary requireCourse(Long courseId) {
        return courseGateway.findCourse(courseId)
                .orElseThrow(() -> new CourseNotFoundException(courseId));
    }

    /** Ownership check: admins always pass; trainers only for their own course; learners never. */
    private static void requireCanManage(CourseSummary course, CurrentUser actor) {
        boolean ownsCourse = actor.isTrainer() && course.trainerId().equals(actor.userId());
        if (!actor.isAdmin() && !ownsCourse) {
            throw AssessmentAccessDeniedException.notCourseOwner();
        }
    }

    private void requireEnrolled(CurrentUser learner, Long courseId) {
        if (!enrollmentGateway.isActivelyEnrolled(learner.userId(), courseId)) {
            throw AssessmentAccessDeniedException.notEnrolled();
        }
    }

    /**
     * Rules the DTO annotations can't express. Question numbers in messages start at 1,
     * so the trainer knows exactly which question to fix.
     */
    private static void validateQuestions(List<QuestionRequest> questions) {
        for (int i = 0; i < questions.size(); i++) {
            QuestionRequest question = questions.get(i);
            String label = "Question " + (i + 1);

            long correctCount = question.options().stream().filter(OptionRequest::correct).count();
            if (correctCount != 1) {
                throw new InvalidQuestionException(label + " must have exactly one correct option (found " + correctCount + ").");
            }
            if (question.type() == QuestionType.TRUE_FALSE && question.options().size() != 2) {
                throw new InvalidQuestionException(label + " is TRUE_FALSE and must have exactly 2 options.");
            }
        }
    }
}
