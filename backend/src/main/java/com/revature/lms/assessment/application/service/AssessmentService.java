package com.revature.lms.assessment.application.service;

import com.revature.lms.assessment.application.dto.AssessmentResponse;
import com.revature.lms.assessment.application.dto.AssessmentSummaryResponse;
import com.revature.lms.assessment.application.dto.CreateAssessmentRequest;
import com.revature.lms.assessment.application.dto.OptionRequest;
import com.revature.lms.assessment.application.dto.QuestionRequest;
import com.revature.lms.assessment.application.dto.TestCaseRequest;
import com.revature.lms.assessment.application.dto.UpdateSettingsRequest;
import com.revature.lms.assessment.application.mapper.AssessmentMapper;
import com.revature.lms.assessment.application.service.CourseGateway.CourseSummary;
import com.revature.lms.assessment.config.AssessmentConfig;
import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.enums.AssessmentStatus;
import com.revature.lms.assessment.domain.enums.QuestionType;
import com.revature.lms.assessment.exception.AssessmentAccessDeniedException;
import com.revature.lms.assessment.exception.AssessmentNotEditableException;
import com.revature.lms.assessment.exception.AssessmentNotFoundException;
import com.revature.lms.assessment.exception.CourseNotFoundException;
import com.revature.lms.assessment.exception.InvalidQuestionException;
import com.revature.lms.assessment.exception.InvalidSettingsException;
import com.revature.lms.assessment.exception.InvalidStatusTransitionException;
import com.revature.lms.assessment.repository.AssessmentRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Business rules for quizzes.
 *
 * Who may do what:
 * - Manage (create, edit, settings, publish/close/reopen/archive, delete, see correct answers):
 *   the course's own trainer, or an admin.
 * - Read: learners with an ACTIVE enrolment, only PUBLISHED or CLOSED quizzes, never the correct answers.
 *
 * Lifecycle: DRAFT -> PUBLISHED <-> CLOSED, PUBLISHED/CLOSED -> ARCHIVED. Soft delete in any status.
 *
 * Changes to a loaded entity inside a @Transactional method are saved automatically at commit
 * (JPA "dirty checking"), so most methods don't call save().
 */
@Service
public class AssessmentService {

    private final AssessmentRepository assessmentRepository;
    private final CourseGateway courseGateway;
    private final LearnerEnrollmentGateway enrollmentGateway;
    private final AssessmentMapper mapper;
    private final CodingSettings codingSettings;
    private final Clock clock;

    public AssessmentService(AssessmentRepository assessmentRepository,
                             CourseGateway courseGateway,
                             LearnerEnrollmentGateway enrollmentGateway,
                             AssessmentMapper mapper,
                             CodingSettings codingSettings,
                             @Qualifier(AssessmentConfig.CLOCK) Clock clock) {
        this.assessmentRepository = assessmentRepository;
        this.courseGateway = courseGateway;
        this.enrollmentGateway = enrollmentGateway;
        this.mapper = mapper;
        this.codingSettings = codingSettings;
        this.clock = clock;
    }

    // ================================================================== trainer / admin: build

    /** Creates a DRAFT quiz with all its questions and options in one transaction. */
    @Transactional
    public AssessmentResponse create(Long courseId, CreateAssessmentRequest request, CurrentUser actor) {
        CourseSummary course = requireCourse(courseId);
        requireCanManage(course, actor);
        validateQuestions(request.questions());
        validateDueDate(request.dueAt());

        Assessment assessment = mapper.toNewAssessment(courseId, request);
        assessment.setCreatedBy(actor.userId());
        assessment.setUpdatedBy(actor.userId());

        return mapper.toResponse(assessmentRepository.save(assessment), true);
    }

    /**
     * Replaces everything (details, settings and ALL questions) of a quiz that is still a DRAFT.
     * Once published, questions are locked so every attempt matches the questions it answered.
     */
    @Transactional
    public AssessmentResponse updateDraft(Long assessmentId, CreateAssessmentRequest request, CurrentUser actor) {
        Assessment assessment = requireManagedAssessment(assessmentId, actor);
        if (assessment.getStatus() != AssessmentStatus.DRAFT) {
            throw new AssessmentNotEditableException(
                    "Questions can only be changed while the assessment is a DRAFT; this one is "
                            + assessment.getStatus() + ".");
        }
        validateQuestions(request.questions());
        validateDueDate(request.dueAt());

        mapper.applyDetails(assessment, request);
        assessment.clearQuestions();
        // Send the DELETEs now: otherwise Hibernate would INSERT the new question 1 first and clash
        // with the old question 1 on UNIQUE (assessment_id, position).
        assessmentRepository.flush();
        mapper.addQuestions(assessment, request.questions());
        assessment.setUpdatedBy(actor.userId());
        return mapper.toResponse(assessment, true);
    }

    /**
     * Changes max attempts, time limit and due date - allowed even while PUBLISHED or CLOSED,
     * because none of them changes what earlier attempts answered. Lowering maxAttempts never
     * removes attempts: it only stops new ones.
     */
    @Transactional
    public AssessmentResponse updateSettings(Long assessmentId, UpdateSettingsRequest request, CurrentUser actor) {
        Assessment assessment = requireManagedAssessment(assessmentId, actor);
        if (assessment.getStatus() == AssessmentStatus.ARCHIVED) {
            throw new AssessmentNotEditableException("An archived assessment cannot be changed.");
        }
        validateDueDate(request.dueAt());

        assessment.setMaxAttempts(request.maxAttempts());
        assessment.setTimeLimitMinutes(request.timeLimitMinutes());
        assessment.setDueAt(request.dueAt());
        assessment.setUpdatedBy(actor.userId());
        return mapper.toResponse(assessment, true);
    }

    // ================================================================== trainer / admin: lifecycle

    /** DRAFT -> PUBLISHED. Needs at least one question and a due date (if any) in the future. */
    @Transactional
    public AssessmentResponse publish(Long assessmentId, CurrentUser actor) {
        Assessment assessment = requireManagedAssessment(assessmentId, actor);
        requireStatus(assessment, AssessmentStatus.DRAFT, "published");
        if (assessment.getQuestions().isEmpty()) {
            throw new InvalidStatusTransitionException("An assessment needs at least one question to be published.");
        }
        if (assessment.isPastDue(now())) {
            throw new InvalidStatusTransitionException("The due date has already passed; move it to the future first.");
        }

        assessment.setStatus(AssessmentStatus.PUBLISHED);
        assessment.setPublishedAt(now());
        assessment.setUpdatedBy(actor.userId());
        return mapper.toResponse(assessment, true);
    }

    /** PUBLISHED -> CLOSED: learners keep seeing it (and their results) but can't start new attempts. */
    @Transactional
    public AssessmentResponse close(Long assessmentId, CurrentUser actor) {
        Assessment assessment = requireManagedAssessment(assessmentId, actor);
        requireStatus(assessment, AssessmentStatus.PUBLISHED, "closed");
        return changeStatus(assessment, AssessmentStatus.CLOSED, actor);
    }

    /** CLOSED -> PUBLISHED. Blocked while the due date is in the past (it would still be closed). */
    @Transactional
    public AssessmentResponse reopen(Long assessmentId, CurrentUser actor) {
        Assessment assessment = requireManagedAssessment(assessmentId, actor);
        requireStatus(assessment, AssessmentStatus.CLOSED, "reopened");
        if (assessment.isPastDue(now())) {
            throw new InvalidStatusTransitionException(
                    "The due date has passed; move it to the future (settings) before reopening.");
        }
        return changeStatus(assessment, AssessmentStatus.PUBLISHED, actor);
    }

    /** PUBLISHED or CLOSED -> ARCHIVED (hidden from learners). A DRAFT is simply deleted instead. */
    @Transactional
    public AssessmentResponse archive(Long assessmentId, CurrentUser actor) {
        Assessment assessment = requireManagedAssessment(assessmentId, actor);
        if (assessment.getStatus() != AssessmentStatus.PUBLISHED && assessment.getStatus() != AssessmentStatus.CLOSED) {
            throw new InvalidStatusTransitionException(
                    "Only a PUBLISHED or CLOSED assessment can be archived; this one is " + assessment.getStatus() + ".");
        }
        return changeStatus(assessment, AssessmentStatus.ARCHIVED, actor);
    }

    /**
     * Soft delete, allowed in any status: the row stays (is_active = false) so attempts and results
     * are never lost; the quiz just disappears from every list and lookup.
     */
    @Transactional
    public void delete(Long assessmentId, CurrentUser actor) {
        Assessment assessment = requireManagedAssessment(assessmentId, actor);
        assessment.setActive(false);
        assessment.setUpdatedBy(actor.userId());
    }

    // ================================================================== reading

    /** A course's quizzes: everything for its trainer/admins; PUBLISHED and CLOSED ones for enrolled learners. */
    @Transactional(readOnly = true)
    public List<AssessmentSummaryResponse> listForCourse(Long courseId, CurrentUser actor) {
        CourseSummary course = requireCourse(courseId);

        List<Assessment> assessments;
        if (actor.isLearner()) {
            requireEnrolled(actor, courseId);
            assessments = assessmentRepository.findByCourseIdAndStatusInAndActiveTrueOrderByIdAsc(
                    courseId, AssessmentStatus.VISIBLE_TO_LEARNERS);
        } else {
            requireCanManage(course, actor);
            assessments = assessmentRepository.findByCourseIdAndActiveTrueOrderByIdAsc(courseId);
        }
        return assessments.stream().map(mapper::toSummary).toList();
    }

    /**
     * One quiz with its questions. Learners get it without the correct answers, and a learner asking
     * for a quiz they may not see (DRAFT/ARCHIVED) gets 404, not 403, so they can't tell it exists.
     */
    @Transactional(readOnly = true)
    public AssessmentResponse getById(Long assessmentId, CurrentUser actor) {
        Assessment assessment = requireAssessment(assessmentId);
        CourseSummary course = requireCourse(assessment.getCourseId());

        if (actor.isLearner()) {
            requireEnrolled(actor, course.id());
            if (!assessment.isVisibleToLearners()) {
                throw new AssessmentNotFoundException(assessmentId);
            }
            return mapper.toResponse(assessment, false);
        }

        requireCanManage(course, actor);
        return mapper.toResponse(assessment, true);
    }

    // ================================================================== rule helpers

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    private Assessment requireAssessment(Long assessmentId) {
        return assessmentRepository.findByIdAndActiveTrue(assessmentId)
                .orElseThrow(() -> new AssessmentNotFoundException(assessmentId));
    }

    /** Loads an active quiz and checks the caller may manage it (404 first, then 403). */
    private Assessment requireManagedAssessment(Long assessmentId, CurrentUser actor) {
        Assessment assessment = requireAssessment(assessmentId);
        requireCanManage(requireCourse(assessment.getCourseId()), actor);
        return assessment;
    }

    private CourseSummary requireCourse(Long courseId) {
        return courseGateway.findCourse(courseId)
                .orElseThrow(() -> new CourseNotFoundException(courseId));
    }

    /** Ownership check (shared with AttemptService): admins always; trainers only for their own course. */
    private static void requireCanManage(CourseSummary course, CurrentUser actor) {
        AccessRules.requireCanManage(course, actor);
    }

    private void requireEnrolled(CurrentUser learner, Long courseId) {
        if (!enrollmentGateway.isActivelyEnrolled(learner.userId(), courseId)) {
            throw AssessmentAccessDeniedException.notEnrolled();
        }
    }

    private static void requireStatus(Assessment assessment, AssessmentStatus expected, String action) {
        if (assessment.getStatus() != expected) {
            throw new InvalidStatusTransitionException("Only a " + expected + " assessment can be " + action
                    + "; this one is " + assessment.getStatus() + ".");
        }
    }

    private AssessmentResponse changeStatus(Assessment assessment, AssessmentStatus newStatus, CurrentUser actor) {
        assessment.setStatus(newStatus);
        assessment.setUpdatedBy(actor.userId());
        return mapper.toResponse(assessment, true);
    }

    /** A due date is optional, but if given it must be in the future. */
    private void validateDueDate(OffsetDateTime dueAt) {
        if (dueAt != null && !dueAt.isAfter(now())) {
            throw new InvalidSettingsException("The due date must be in the future.");
        }
    }

    /**
     * Rules the DTO annotations can't express. Question numbers in messages start at 1,
     * so the trainer knows exactly which question to fix.
     */
    private void validateQuestions(List<QuestionRequest> questions) {
        for (int i = 0; i < questions.size(); i++) {
            QuestionRequest question = questions.get(i);
            String label = "Question " + (i + 1);
            if (question.type() == QuestionType.CODING) {
                validateCodingQuestion(question, label);
            } else {
                validateChoiceQuestion(question, label);
            }
        }
    }

    /** Choice questions: 2-6 options (exactly 2 for TRUE_FALSE), exactly one correct, no coding fields. */
    private static void validateChoiceQuestion(QuestionRequest question, String label) {
        List<OptionRequest> options = question.optionsOrEmpty();
        if (!question.testCasesOrEmpty().isEmpty() || question.language() != null || question.starterCode() != null) {
            throw new InvalidQuestionException(label + " is not a CODING question, so it can't have test cases, "
                    + "a language or starter code.");
        }
        if (options.size() < 2 || options.size() > 6) {
            throw new InvalidQuestionException(label + " must have 2 to 6 options (found " + options.size() + ").");
        }
        long correctCount = options.stream().filter(OptionRequest::correct).count();
        if (correctCount != 1) {
            throw new InvalidQuestionException(label + " must have exactly one correct option (found " + correctCount + ").");
        }
        if (question.type() == QuestionType.TRUE_FALSE && options.size() != 2) {
            throw new InvalidQuestionException(label + " is TRUE_FALSE and must have exactly 2 options.");
        }
    }

    /**
     * CODING questions: only when coding is enabled on this server; no options; a language;
     * 1-20 test cases with at least one sample (so learners know the expected input/output format).
     */
    private void validateCodingQuestion(QuestionRequest question, String label) {
        if (!codingSettings.isEnabled()) {
            throw new InvalidQuestionException(label + " is a CODING question, but coding questions are not enabled "
                    + "on this server.");
        }
        if (!question.optionsOrEmpty().isEmpty()) {
            throw new InvalidQuestionException(label + " is a CODING question and can't have options.");
        }
        if (question.language() == null) {
            throw new InvalidQuestionException(label + " is a CODING question and needs a language.");
        }
        List<TestCaseRequest> testCases = question.testCasesOrEmpty();
        if (testCases.isEmpty()) {
            throw new InvalidQuestionException(label + " needs at least one test case.");
        }
        if (testCases.stream().noneMatch(TestCaseRequest::sample)) {
            throw new InvalidQuestionException(label + " needs at least one sample test case that learners can see.");
        }
    }
}
