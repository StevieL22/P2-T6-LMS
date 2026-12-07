package com.revature.lms.assessment.service;

import com.revature.lms.assessment.domain.Assessment;
import com.revature.lms.assessment.domain.AssessmentStatus;
import com.revature.lms.assessment.domain.Attempt;
import com.revature.lms.assessment.domain.AttemptAnswer;
import com.revature.lms.assessment.domain.Question;
import com.revature.lms.assessment.domain.QuestionOption;
import com.revature.lms.assessment.domain.QuestionType;
import com.revature.lms.assessment.dto.AssessmentDtos.AnswerRequest;
import com.revature.lms.assessment.dto.AssessmentDtos.AssessmentResponse;
import com.revature.lms.assessment.dto.AssessmentDtos.AssessmentSummaryResponse;
import com.revature.lms.assessment.dto.AssessmentDtos.AttemptResultResponse;
import com.revature.lms.assessment.dto.AssessmentDtos.CreateAssessmentRequest;
import com.revature.lms.assessment.dto.AssessmentDtos.OptionRequest;
import com.revature.lms.assessment.dto.AssessmentDtos.OptionView;
import com.revature.lms.assessment.dto.AssessmentDtos.QuestionRequest;
import com.revature.lms.assessment.dto.AssessmentDtos.QuestionResult;
import com.revature.lms.assessment.dto.AssessmentDtos.QuestionView;
import com.revature.lms.assessment.dto.AssessmentDtos.SubmitAttemptRequest;
import com.revature.lms.assessment.event.AttemptGradedEvent;
import com.revature.lms.assessment.repository.AssessmentRepository;
import com.revature.lms.assessment.repository.AttemptAnswerRepository;
import com.revature.lms.assessment.repository.AttemptRepository;
import com.revature.lms.assessment.repository.QuestionOptionRepository;
import com.revature.lms.assessment.repository.QuestionRepository;
import com.revature.lms.common.exception.M4Exception;
import com.revature.lms.course.domain.Course;
import com.revature.lms.course.repository.CourseRepository;
import com.revature.lms.enrolment.domain.Enrolment;
import com.revature.lms.enrolment.domain.EnrolmentStatus;
import com.revature.lms.enrolment.repository.EnrolmentRepository;
import com.revature.lms.identity.domain.enums.RoleName;
import com.revature.lms.identity.security.LmsUserPrincipal;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class AssessmentService {

    private final AssessmentRepository assessments;
    private final QuestionRepository questions;
    private final QuestionOptionRepository options;
    private final AttemptRepository attempts;
    private final AttemptAnswerRepository answers;
    private final EnrolmentRepository enrolments;
    private final CourseRepository courses;
    private final ApplicationEventPublisher events;

    public AssessmentService(AssessmentRepository assessments, QuestionRepository questions,
                             QuestionOptionRepository options, AttemptRepository attempts,
                             AttemptAnswerRepository answers, EnrolmentRepository enrolments,
                             CourseRepository courses, ApplicationEventPublisher events) {
        this.assessments = assessments;
        this.questions = questions;
        this.options = options;
        this.attempts = attempts;
        this.answers = answers;
        this.enrolments = enrolments;
        this.courses = courses;
        this.events = events;
    }

    @Transactional
    public AssessmentResponse create(Long courseId, CreateAssessmentRequest request, LmsUserPrincipal actor) {
        Course course = course(courseId);
        requireCourseOwner(course, actor);
        validateQuestions(request.questions());

        Assessment assessment = assessments.saveAndFlush(new Assessment(courseId, request.title().strip(),
                blankToNull(request.description()), request.passMarkPercent(), request.timeLimitMinutes(),
                request.maxAttempts(), actor.userId()));
        for (int questionIndex = 0; questionIndex < request.questions().size(); questionIndex++) {
            QuestionRequest questionRequest = request.questions().get(questionIndex);
            Question question = questions.saveAndFlush(new Question(assessment.getId(), questionRequest.text().strip(),
                    questionRequest.type(), questionRequest.points(), questionIndex + 1L, actor.userId()));
            List<QuestionOption> questionOptions = new ArrayList<>();
            for (int optionIndex = 0; optionIndex < questionRequest.options().size(); optionIndex++) {
                OptionRequest option = questionRequest.options().get(optionIndex);
                questionOptions.add(new QuestionOption(question.getId(), option.text().strip(), option.correct(),
                        optionIndex + 1L, actor.userId()));
            }
            options.saveAllAndFlush(questionOptions);
        }
        return response(assessment, false);
    }

    @Transactional
    public AssessmentResponse publish(Long assessmentId, LmsUserPrincipal actor) {
        Assessment assessment = assessments.findForUpdateById(assessmentId)
                .orElseThrow(() -> assessmentNotFound());
        requireCourseOwner(course(assessment.getCourseId()), actor);
        if (assessment.getStatus() != AssessmentStatus.DRAFT) {
            throw M4Exception.conflict("INVALID_STATUS_TRANSITION", "Only a draft assessment can be published.");
        }
        if (questions.findByAssessmentIdOrderByPositionAsc(assessmentId).isEmpty()) {
            throw M4Exception.conflict("ASSESSMENT_EMPTY", "Add at least one question before publishing.");
        }
        assessment.setStatus(AssessmentStatus.PUBLISHED);
        assessment.setUpdatedAt(OffsetDateTime.now());
        return response(assessment, false);
    }

    @Transactional(readOnly = true)
    public List<AssessmentSummaryResponse> listForCourse(Long courseId, LmsUserPrincipal actor) {
        Course course = course(courseId);
        boolean learner = actor.role() == RoleName.LEARNER;
        if (learner) {
            requireEnrolment(courseId, actor.userId());
        } else {
            requireCourseOwner(course, actor);
        }

        return assessments.findByCourseIdOrderByIdAsc(courseId).stream()
                .filter(assessment -> !learner || assessment.getStatus() == AssessmentStatus.PUBLISHED)
                .map(this::summary)
                .toList();
    }

    @Transactional(readOnly = true)
    public AssessmentResponse getAssessment(Long assessmentId, LmsUserPrincipal actor) {
        Assessment assessment = assessments.findById(assessmentId)
                .orElseThrow(() -> assessmentNotFound());
        Course course = course(assessment.getCourseId());
        boolean learner = actor.role() == RoleName.LEARNER;
        if (learner) {
            requireEnrolment(course.getCourseId(), actor.userId());
            if (assessment.getStatus() != AssessmentStatus.PUBLISHED) {
                throw M4Exception.notFound("ASSESSMENT_NOT_FOUND", "Assessment not found.");
            }
        } else {
            requireCourseOwner(course, actor);
        }
        return response(assessment, learner);
    }

    @Transactional
    public AttemptResultResponse submit(Long assessmentId, SubmitAttemptRequest request, LmsUserPrincipal learner) {
        Assessment assessment = assessments.findForUpdateById(assessmentId)
                .orElseThrow(() -> assessmentNotFound());
        if (assessment.getStatus() != AssessmentStatus.PUBLISHED) {
            throw M4Exception.conflict("ASSESSMENT_NOT_PUBLISHED", "This assessment is not published.");
        }
        Course course = course(assessment.getCourseId());
        Enrolment enrolment = requireEnrolment(course.getCourseId(), learner.userId());
        List<Question> assessmentQuestions = questions.findByAssessmentIdOrderByPositionAsc(assessmentId);
        if (assessmentQuestions.isEmpty()) {
            throw M4Exception.conflict("ASSESSMENT_EMPTY", "This assessment has no questions.");
        }
        validateAnswers(request.answers(), assessmentQuestions);

        long previousAttempts = attempts.countByAssessmentIdAndUserId(assessmentId, learner.userId());
        if (assessment.getMaxAttempts() != null && previousAttempts >= assessment.getMaxAttempts()) {
            throw M4Exception.conflict("MAX_ATTEMPTS_REACHED", "You have used all available attempts.");
        }

        int attemptNumber = attempts.findTopByAssessmentIdAndUserIdOrderByAttemptNumberDesc(assessmentId, learner.userId())
                .map(previous -> previous.getAttemptNumber() + 1)
                .orElse(1);
        Map<Long, QuestionOption> selectedOptions = selectedOptions(request.answers(), assessmentQuestions);
        long maxScore = assessmentQuestions.stream().mapToLong(Question::getPoints).sum();
        long score = 0;
        List<AttemptAnswer> attemptAnswers = new ArrayList<>();
        for (Question question : assessmentQuestions) {
            QuestionOption selected = selectedOptions.get(question.getId());
            boolean correct = selected != null && selected.isCorrect();
            long pointsAwarded = correct ? question.getPoints() : 0;
            score += pointsAwarded;
            attemptAnswers.add(new AttemptAnswer(null, question.getId(),
                    selected == null ? null : selected.getId(), correct, pointsAwarded));
        }
        BigDecimal scorePercent = BigDecimal.valueOf(score)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(maxScore), 2, RoundingMode.HALF_UP);
        boolean passed = scorePercent.compareTo(BigDecimal.valueOf(assessment.getPassMarkPercent())) >= 0;
        Attempt attempt = attempts.saveAndFlush(new Attempt(assessmentId, learner.userId(), enrolment.getId(),
                attemptNumber, score, maxScore, scorePercent, passed));
        List<AttemptAnswer> persistedAnswers = attemptAnswers.stream()
                .map(answer -> new AttemptAnswer(attempt.getId(), answer.getQuestionId(), answer.getSelectedOptionId(),
                        answer.isCorrect(), answer.getPointsAwarded()))
                .toList();
        answers.saveAllAndFlush(persistedAnswers);

        int attemptsLeft = assessment.getMaxAttempts() == null
                ? -1 : Math.toIntExact(assessment.getMaxAttempts() - attemptNumber);
        events.publishEvent(new AttemptGradedEvent(learner.userId(), course.getCourseId(), course.getCourseName(),
                scorePercent.doubleValue(), passed, attemptsLeft));
        return attemptResponse(attempt, persistedAnswers);
    }

    @Transactional(readOnly = true)
    public List<AttemptResultResponse> myAttempts(Long assessmentId, LmsUserPrincipal learner) {
        Assessment assessment = assessments.findById(assessmentId)
                .orElseThrow(() -> assessmentNotFound());
        requireEnrolment(assessment.getCourseId(), learner.userId());
        return attempts.findByAssessmentIdAndUserIdOrderBySubmittedAtDescIdDesc(assessmentId, learner.userId())
                .stream().map(attempt -> attemptResponse(attempt, answers.findByAttemptIdOrderByIdAsc(attempt.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public AttemptResultResponse getAttempt(Long attemptId, LmsUserPrincipal actor) {
        Attempt attempt = attempts.findById(attemptId)
                .orElseThrow(() -> M4Exception.notFound("ATTEMPT_NOT_FOUND", "Attempt not found."));
        if (actor.role() == RoleName.LEARNER) {
            if (!attempt.getUserId().equals(actor.userId())) {
                throw M4Exception.forbidden("NOT_ATTEMPT_OWNER", "You can only view your own attempts.");
            }
        } else {
            Assessment assessment = assessments.findById(attempt.getAssessmentId())
                    .orElseThrow(() -> assessmentNotFound());
            requireCourseOwner(course(assessment.getCourseId()), actor);
        }
        return attemptResponse(attempt, answers.findByAttemptIdOrderByIdAsc(attemptId));
    }

    private void validateQuestions(List<QuestionRequest> questionRequests) {
        for (int index = 0; index < questionRequests.size(); index++) {
            QuestionRequest request = questionRequests.get(index);
            long correctCount = request.options().stream().filter(OptionRequest::correct).count();
            if (correctCount != 1) {
                throw M4Exception.badRequest("INVALID_QUESTION", "Question " + (index + 1)
                        + " must have exactly one correct option.");
            }
            if (request.type() == QuestionType.SINGLE_CHOICE && request.options().size() < 2) {
                throw M4Exception.badRequest("INVALID_QUESTION", "Single-choice questions need at least two options.");
            }
            if (request.type() == QuestionType.TRUE_FALSE && request.options().size() != 2) {
                throw M4Exception.badRequest("INVALID_QUESTION", "True/false questions need exactly two options.");
            }
        }
    }

    private void validateAnswers(List<AnswerRequest> submitted, List<Question> assessmentQuestions) {
        Set<Long> expected = new HashSet<>(assessmentQuestions.stream().map(Question::getId).toList());
        Set<Long> answered = new HashSet<>();
        for (AnswerRequest answer : submitted) {
            if (!expected.contains(answer.questionId()) || !answered.add(answer.questionId())) {
                throw M4Exception.badRequest("INVALID_ANSWER", "Answers must include each assessment question once.");
            }
        }
    }

    private Map<Long, QuestionOption> selectedOptions(List<AnswerRequest> submitted, List<Question> assessmentQuestions) {
        Map<Long, Long> selectedIds = new HashMap<>();
        submitted.stream()
                .filter(answer -> answer.selectedOptionId() != null)
                .forEach(answer -> selectedIds.put(answer.questionId(), answer.selectedOptionId()));
        Map<Long, QuestionOption> selected = new HashMap<>();
        for (Question question : assessmentQuestions) {
            Long optionId = selectedIds.get(question.getId());
            if (optionId == null) {
                continue;
            }
            QuestionOption option = options.findById(optionId)
                    .filter(candidate -> candidate.getQuestionId().equals(question.getId()))
                    .orElseThrow(() -> M4Exception.badRequest("INVALID_ANSWER", "An answer option does not belong to its question."));
            selected.put(question.getId(), option);
        }
        return selected;
    }

    private AssessmentResponse response(Assessment assessment, boolean learner) {
        List<QuestionView> questionViews = questions.findByAssessmentIdOrderByPositionAsc(assessment.getId()).stream()
                .map(question -> new QuestionView(question.getId(), question.getText(), question.getType(),
                        Math.toIntExact(question.getPoints()), question.getPosition(),
                        options.findByQuestionIdOrderByPositionAsc(question.getId()).stream()
                                .map(option -> new OptionView(option.getId(), option.getText(), option.getPosition(),
                                        learner ? null : option.isCorrect()))
                                .toList()))
                .toList();
        return new AssessmentResponse(assessment.getId(), assessment.getCourseId(), assessment.getTitle(),
                assessment.getDescription(), Math.toIntExact(assessment.getPassMarkPercent()),
                assessment.getTimeLimitMinutes(), assessment.getMaxAttempts() == null
                ? null : Math.toIntExact(assessment.getMaxAttempts()), assessment.getStatus(), questionViews);
    }

    private AssessmentSummaryResponse summary(Assessment assessment) {
        return new AssessmentSummaryResponse(assessment.getId(), assessment.getCourseId(), assessment.getTitle(),
                assessment.getDescription(), Math.toIntExact(assessment.getPassMarkPercent()),
                assessment.getTimeLimitMinutes(), assessment.getMaxAttempts() == null
                ? null : Math.toIntExact(assessment.getMaxAttempts()),
                assessment.getStatus(), questions.findByAssessmentIdOrderByPositionAsc(assessment.getId()).size());
    }

    private AttemptResultResponse attemptResponse(Attempt attempt, List<AttemptAnswer> attemptAnswers) {
        List<QuestionResult> results = attemptAnswers.stream()
                .map(answer -> new QuestionResult(answer.getQuestionId(), answer.getSelectedOptionId(),
                        answer.isCorrect(), Math.toIntExact(answer.getPointsAwarded())))
                .toList();
        return new AttemptResultResponse(attempt.getId(), attempt.getAssessmentId(), attempt.getAttemptNumber(),
                Math.toIntExact(attempt.getScore()), Math.toIntExact(attempt.getMaxScore()),
                attempt.getScorePercent().doubleValue(), attempt.isPassed(), attempt.getSubmittedAt(), results);
    }

    /**
     * ACTIVE or COMPLETED enrolments can view and take quizzes. An enrolment becomes COMPLETED as soon as
     * every required lesson is done (or straight away when the course has no required lessons), and the
     * learner must still be able to take the course's quizzes after that. Only CANCELLED is refused.
     */
    private Enrolment requireEnrolment(Long courseId, Long learnerId) {
        Enrolment enrolment = enrolments.findByUserIdAndCourseId(learnerId, courseId)
                .orElseThrow(() -> M4Exception.forbidden("NOT_ENROLLED", "You must be enrolled in this course."));
        if (enrolment.getStatus() != EnrolmentStatus.ACTIVE && enrolment.getStatus() != EnrolmentStatus.COMPLETED) {
            throw M4Exception.forbidden("NOT_ENROLLED", "You must be actively enrolled in this course.");
        }
        return enrolment;
    }

    private Course course(Long courseId) {
        return courses.findById(courseId)
                .orElseThrow(() -> M4Exception.notFound("COURSE_NOT_FOUND", "Course not found."));
    }

    private void requireCourseOwner(Course course, LmsUserPrincipal actor) {
        if (actor.role() == RoleName.TRAINER && !course.getTrainerId().equals(actor.userId())) {
            throw M4Exception.forbidden("NOT_COURSE_OWNER", "You can only manage assessments for your own courses.");
        }
    }

    private M4Exception assessmentNotFound() {
        return M4Exception.notFound("ASSESSMENT_NOT_FOUND", "Assessment not found.");
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
