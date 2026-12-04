package com.revature.lms.assessment.application.service;

import com.revature.lms.assessment.application.dto.AttemptResultResponse;
import com.revature.lms.assessment.application.dto.AttemptStartResponse;
import com.revature.lms.assessment.application.dto.RunCodeRequest;
import com.revature.lms.assessment.application.dto.RunSamplesResponse;
import com.revature.lms.assessment.application.dto.SubmitAttemptRequest;
import com.revature.lms.assessment.application.mapper.AssessmentMapper;
import com.revature.lms.assessment.application.mapper.AttemptMapper;
import com.revature.lms.assessment.application.service.CourseGateway.CourseSummary;
import com.revature.lms.assessment.application.service.GradingCalculator.Grade;
import com.revature.lms.assessment.config.AssessmentConfig;
import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.entity.Attempt;
import com.revature.lms.assessment.domain.entity.AttemptAnswer;
import com.revature.lms.assessment.domain.entity.Question;
import com.revature.lms.assessment.domain.entity.QuestionOption;
import com.revature.lms.assessment.domain.enums.AttemptStatus;
import com.revature.lms.assessment.exception.AssessmentAccessDeniedException;
import com.revature.lms.assessment.exception.AssessmentNotAcceptingAttemptsException;
import com.revature.lms.assessment.exception.AssessmentNotFoundException;
import com.revature.lms.assessment.exception.AttemptConflictException;
import com.revature.lms.assessment.exception.AttemptExpiredException;
import com.revature.lms.assessment.exception.AttemptNotFoundException;
import com.revature.lms.assessment.exception.AttemptNotInProgressException;
import com.revature.lms.assessment.exception.CourseNotFoundException;
import com.revature.lms.assessment.exception.InvalidAnswerException;
import com.revature.lms.assessment.exception.MaxAttemptsReachedException;
import com.revature.lms.assessment.repository.AssessmentRepository;
import com.revature.lms.assessment.repository.AttemptRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Taking a quiz. An attempt has two phases so the SERVER can enforce the time limit:
 *  1. start  - checks the learner may take the quiz now; records startedAt and deadlineAt from the server clock.
 *  2. submit - checks the deadline (plus a small grace period), then grades and stores the answers.
 * A countdown in the browser only DISPLAYS the deadline; it is never trusted.
 */
@Service
public class AttemptService {

    /** Extra time accepted after the deadline, for network delay between "Submit" and the server. */
    static final Duration SUBMIT_GRACE = Duration.ofSeconds(30);

    private final AttemptRepository attemptRepository;
    private final AssessmentRepository assessmentRepository;
    private final CourseGateway courseGateway;
    private final LearnerEnrollmentGateway enrollmentGateway;
    private final AssessmentMapper assessmentMapper;
    private final AttemptMapper attemptMapper;
    private final CodingGrader codingGrader;
    private final Clock clock;

    public AttemptService(AttemptRepository attemptRepository,
                          AssessmentRepository assessmentRepository,
                          CourseGateway courseGateway,
                          LearnerEnrollmentGateway enrollmentGateway,
                          AssessmentMapper assessmentMapper,
                          AttemptMapper attemptMapper,
                          CodingGrader codingGrader,
                          @Qualifier(AssessmentConfig.CLOCK) Clock clock) {
        this.attemptRepository = attemptRepository;
        this.assessmentRepository = assessmentRepository;
        this.courseGateway = courseGateway;
        this.enrollmentGateway = enrollmentGateway;
        this.assessmentMapper = assessmentMapper;
        this.attemptMapper = attemptMapper;
        this.codingGrader = codingGrader;
        this.clock = clock;
    }

    // ================================================================== 1. start

    /**
     * Starts an attempt, or gives back the learner's open one (so refreshing the page never burns an attempt).
     * Checks, in order: learner -> quiz exists -> enrolled -> quiz visible -> open attempt (resume, or expire it
     * if its time ran out) -> quiz accepts attempts -> attempts left.
     */
    @Transactional
    public AttemptStartResponse start(Long assessmentId, CurrentUser actor) {
        AccessRules.requireLearner(actor);
        Assessment assessment = requireVisibleAssessmentForLearner(assessmentId, actor);
        OffsetDateTime now = now();

        Optional<Attempt> open = attemptRepository.findByAssessmentIdAndUserIdAndStatus(
                assessmentId, actor.userId(), AttemptStatus.IN_PROGRESS);
        if (open.isPresent()) {
            Attempt openAttempt = open.get();
            if (!isTimeUp(openAttempt, now)) {
                return toStartResponse(openAttempt, assessment, true);
            }
            openAttempt.setStatus(AttemptStatus.EXPIRED);
            // Write the EXPIRED update now. Hibernate normally runs INSERTs before UPDATEs, and the new
            // IN_PROGRESS row would then clash with this one on the "one open attempt" unique index.
            attemptRepository.flush();
        }

        if (!assessment.acceptsNewAttempts(now)) {
            throw new AssessmentNotAcceptingAttemptsException(assessment.isPastDue(now)
                    ? "The due date for this assessment has passed."
                    : "This assessment is " + assessment.getStatus() + " and does not accept new attempts.");
        }

        long used = attemptRepository.countByAssessmentIdAndUserId(assessmentId, actor.userId());
        if (used >= assessment.getMaxAttempts()) {
            throw new MaxAttemptsReachedException(assessment.getMaxAttempts());
        }

        Attempt attempt = Attempt.builder()
                .assessment(assessment)
                .userId(actor.userId())
                .attemptNumber(used + 1)
                .status(AttemptStatus.IN_PROGRESS)
                .startedAt(now)
                .deadlineAt(assessment.getTimeLimitMinutes() == null ? null : now.plusMinutes(assessment.getTimeLimitMinutes()))
                .build();
        try {
            // saveAndFlush (not save) so a unique-rule clash happens HERE, where we can turn it into a clear 409.
            attempt = attemptRepository.saveAndFlush(attempt);
        } catch (DataIntegrityViolationException raceLost) {
            throw new AttemptConflictException();
        }
        return toStartResponse(attempt, assessment, false);
    }

    // ================================================================== 2. submit

    /**
     * Grades and stores an attempt. Too late -> the attempt becomes EXPIRED and the learner gets 409.
     * noRollbackFor: an exception normally undoes the transaction, which would also undo "EXPIRED";
     * this keeps it, so the expired attempt still counts as used.
     */
    @Transactional(noRollbackFor = AttemptExpiredException.class)
    public AttemptResultResponse submit(Long attemptId, SubmitAttemptRequest request, CurrentUser actor) {
        Attempt attempt = requireOwnOpenAttempt(attemptId, actor);
        OffsetDateTime now = now();

        Assessment assessment = attempt.getAssessment();
        List<AttemptAnswer> gradedAnswers = gradeAnswers(assessment, request.answers());
        long earned = gradedAnswers.stream().mapToLong(AttemptAnswer::getPointsAwarded).sum();
        long total = assessment.getTotalPoints();
        Grade grade = GradingCalculator.grade(earned, total, assessment.getPassingScore());

        // Only now, after every answer was validated, change the attempt.
        gradedAnswers.forEach(attempt::addAnswer);
        attempt.setEarnedPoints(earned);
        attempt.setTotalPoints(total);
        attempt.setScore(grade.score());
        attempt.setPassed(grade.passed());
        attempt.setStatus(AttemptStatus.SUBMITTED);
        attempt.setSubmittedAt(now);
        return attemptMapper.toResult(attempt);
    }

    // ================================================================== 2b. run samples (CODING)

    /**
     * Runs the learner's current code against the SAMPLE tests of one CODING question, while the attempt
     * is open. Nothing is saved - it only helps the learner before they submit. Same checks as submit.
     */
    @Transactional(noRollbackFor = AttemptExpiredException.class)
    public RunSamplesResponse runSamples(Long attemptId, Long questionId, RunCodeRequest request, CurrentUser actor) {
        Attempt attempt = requireOwnOpenAttempt(attemptId, actor);
        Question question = attempt.getAssessment().getQuestions().stream()
                .filter(q -> q.getId().equals(questionId))
                .findFirst()
                .orElseThrow(() -> new InvalidAnswerException("Question " + questionId + " is not part of this assessment."));
        if (!question.isCoding()) {
            throw new InvalidAnswerException("Question " + questionId + " is not a coding question.");
        }
        return codingGrader.runSamples(question, request.code());
    }

    // ================================================================== 3-5. reading

    /** A learner's own attempts at one quiz (PUBLISHED or CLOSED), attempt 1 first. */
    @Transactional(readOnly = true)
    public List<AttemptResultResponse> myAttempts(Long assessmentId, CurrentUser actor) {
        AccessRules.requireLearner(actor);
        requireVisibleAssessmentForLearner(assessmentId, actor);
        return attemptRepository.findByAssessmentIdAndUserIdOrderByAttemptNumberAsc(assessmentId, actor.userId())
                .stream().map(attemptMapper::toResult).toList();
    }

    /** One attempt: for the learner who made it, the course's trainer, or an admin. */
    @Transactional(readOnly = true)
    public AttemptResultResponse getAttempt(Long attemptId, CurrentUser actor) {
        Attempt attempt = requireAttempt(attemptId);
        if (actor.isLearner()) {
            if (!attempt.getUserId().equals(actor.userId())) {
                throw AssessmentAccessDeniedException.notAttemptOwner();
            }
        } else {
            AccessRules.requireCanManage(requireCourse(attempt.getAssessment().getCourseId()), actor);
        }
        return attemptMapper.toResult(attempt);
    }

    /** Every learner's attempts at one quiz, newest first, one page at a time (course trainer / admin). */
    @Transactional(readOnly = true)
    public Page<AttemptResultResponse> attemptsForAssessment(Long assessmentId, Pageable pageable, CurrentUser actor) {
        Assessment assessment = requireAssessment(assessmentId);
        AccessRules.requireCanManage(requireCourse(assessment.getCourseId()), actor);
        return attemptRepository.findByAssessmentIdOrderBySubmittedAtDesc(assessmentId, pageable)
                .map(attemptMapper::toResult);
    }

    // ================================================================== helpers

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    /**
     * Learner only -> attempt exists -> it's theirs -> still IN_PROGRESS -> not past deadline + grace
     * (if it is, it becomes EXPIRED and 409 - callers use noRollbackFor so EXPIRED is kept).
     */
    private Attempt requireOwnOpenAttempt(Long attemptId, CurrentUser actor) {
        AccessRules.requireLearner(actor);
        Attempt attempt = requireAttempt(attemptId);
        if (!attempt.getUserId().equals(actor.userId())) {
            throw AssessmentAccessDeniedException.notAttemptOwner();
        }
        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            throw new AttemptNotInProgressException("This attempt is already " + attempt.getStatus() + ".");
        }
        if (isTimeUp(attempt, now())) {
            attempt.setStatus(AttemptStatus.EXPIRED);
            throw new AttemptExpiredException();
        }
        return attempt;
    }

    /** True when the attempt has a deadline and it passed more than SUBMIT_GRACE ago. */
    private static boolean isTimeUp(Attempt attempt, OffsetDateTime now) {
        return attempt.getDeadlineAt() != null && now.isAfter(attempt.getDeadlineAt().plus(SUBMIT_GRACE));
    }

    /**
     * Checks every answer and works out its points, WITHOUT changing anything yet.
     * Each question must belong to this quiz and be answered once. A choice answer needs an option of that
     * question; a CODING answer needs code, which is run against ALL its test cases (CodingGrader).
     * Answers are checked first and code is run last, so a bad answer never wastes a run.
     */
    private List<AttemptAnswer> gradeAnswers(Assessment assessment, List<SubmitAttemptRequest.Answer> answers) {
        Map<Long, Question> questionsById = assessment.getQuestions().stream()
                .collect(Collectors.toMap(Question::getId, Function.identity()));
        Set<Long> answeredQuestions = new HashSet<>();
        List<AttemptAnswer> graded = new ArrayList<>();
        Map<Integer, CodeToGrade> codeAnswers = new LinkedHashMap<>();

        for (SubmitAttemptRequest.Answer answer : answers) {
            Question question = questionsById.get(answer.questionId());
            if (question == null) {
                throw new InvalidAnswerException("Question " + answer.questionId() + " is not part of this assessment.");
            }
            if (!answeredQuestions.add(question.getId())) {
                throw new InvalidAnswerException("Question " + question.getId() + " was answered more than once.");
            }
            if (question.isCoding()) {
                if (answer.selectedOptionId() != null || answer.code() == null || answer.code().isBlank()) {
                    throw new InvalidAnswerException("Question " + question.getId() + " is a coding question: send code, not an option.");
                }
                codeAnswers.put(graded.size(), new CodeToGrade(question, answer.code()));
                graded.add(null);   // filled in below, after every answer was checked
                continue;
            }
            if (answer.code() != null || answer.selectedOptionId() == null) {
                throw new InvalidAnswerException("Question " + question.getId() + " needs a selected option.");
            }
            QuestionOption chosen = question.getOptions().stream()
                    .filter(option -> option.getId().equals(answer.selectedOptionId()))
                    .findFirst()
                    .orElseThrow(() -> new InvalidAnswerException(
                            "Option " + answer.selectedOptionId() + " does not belong to question " + question.getId() + "."));

            long points = chosen.isCorrect() ? question.getPoints() : 0L;
            graded.add(AttemptAnswer.builder()
                    .questionId(question.getId())
                    .selectedOptionId(chosen.getId())
                    .correct(chosen.isCorrect())
                    .pointsAwarded(points)
                    .build());
        }
        codeAnswers.forEach((index, toGrade) -> {
            CodingGrader.GradedCode result = codingGrader.grade(toGrade.question(), toGrade.code());
            graded.set(index, AttemptAnswer.builder()
                    .questionId(toGrade.question().getId())
                    .codeAnswer(toGrade.code())
                    .testsPassed(result.testsPassed())
                    .testsTotal(result.testsTotal())
                    .correct(result.allPassed())
                    .pointsAwarded(result.pointsAwarded())
                    .build());
        });
        return graded;
    }

    private record CodeToGrade(Question question, String code) {
    }

    /** Quiz exists, learner is enrolled, and the quiz is one learners may see (else 404, so drafts stay hidden). */
    private Assessment requireVisibleAssessmentForLearner(Long assessmentId, CurrentUser learner) {
        Assessment assessment = requireAssessment(assessmentId);
        if (!enrollmentGateway.isActivelyEnrolled(learner.userId(), assessment.getCourseId())) {
            throw AssessmentAccessDeniedException.notEnrolled();
        }
        if (!assessment.isVisibleToLearners()) {
            throw new AssessmentNotFoundException(assessmentId);
        }
        return assessment;
    }

    private Assessment requireAssessment(Long assessmentId) {
        return assessmentRepository.findByIdAndActiveTrue(assessmentId)
                .orElseThrow(() -> new AssessmentNotFoundException(assessmentId));
    }

    private Attempt requireAttempt(Long attemptId) {
        return attemptRepository.findById(attemptId).orElseThrow(() -> new AttemptNotFoundException(attemptId));
    }

    private CourseSummary requireCourse(Long courseId) {
        return courseGateway.findCourse(courseId).orElseThrow(() -> new CourseNotFoundException(courseId));
    }

    private AttemptStartResponse toStartResponse(Attempt attempt, Assessment assessment, boolean resumed) {
        return new AttemptStartResponse(
                attempt.getId(),
                assessment.getId(),
                attempt.getAttemptNumber(),
                assessment.getMaxAttempts(),
                attempt.getStartedAt(),
                attempt.getDeadlineAt(),
                resumed,
                assessmentMapper.toResponse(assessment, false));
    }
}
