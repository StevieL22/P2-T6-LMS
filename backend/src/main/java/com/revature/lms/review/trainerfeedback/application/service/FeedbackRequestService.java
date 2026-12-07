package com.revature.lms.review.trainerfeedback.application.service;

import com.revature.lms.review.application.service.CourseGateway;
import com.revature.lms.review.application.service.CourseGateway.CourseInfo;
import com.revature.lms.review.application.service.ReviewActor;
import com.revature.lms.review.config.ReviewConfig;
import com.revature.lms.review.exception.CourseNotFoundException;
import com.revature.lms.review.exception.ReviewAccessDeniedException;
import com.revature.lms.review.trainerfeedback.application.dto.FeedbackRequestCreateRequest;
import com.revature.lms.review.trainerfeedback.application.dto.TeachingFeedbackResponse;
import com.revature.lms.review.trainerfeedback.application.dto.TrainerFeedbackCourseResponse;
import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackRequest;
import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackSubmission;
import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackRequestStatus;
import com.revature.lms.review.trainerfeedback.event.FeedbackRequestedEvent;
import com.revature.lms.review.trainerfeedback.exception.FeedbackRequestAlreadyOpenException;
import com.revature.lms.review.trainerfeedback.exception.FeedbackRequestClosedException;
import com.revature.lms.review.trainerfeedback.exception.FeedbackRequestNotFoundException;
import com.revature.lms.review.trainerfeedback.exception.InvalidFeedbackException;
import com.revature.lms.review.trainerfeedback.repository.TrainerFeedbackRequestRepository;
import com.revature.lms.review.trainerfeedback.repository.TrainerFeedbackSubmissionRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.revature.lms.review.trainerfeedback.application.service.TrainerFeedbackRules.MIN_RESPONSES_FOR_RESULTS;

/**
 * Trainer side of trainer feedback (FR-M5-20..23): request feedback on an OWN course (one open request per
 * course), close it early, and read ANONYMOUS results - averages and comments only from 3 answers on.
 * Results never contain learner ids or names (see TeachingFeedbackResponse).
 */
@Service
@Transactional(readOnly = true)
public class FeedbackRequestService {

    private final TrainerFeedbackRequestRepository requests;
    private final TrainerFeedbackSubmissionRepository submissions;
    private final CourseGateway courses;
    private final FeedbackEnrollmentGateway enrollments;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public FeedbackRequestService(TrainerFeedbackRequestRepository requests, TrainerFeedbackSubmissionRepository submissions,
                                  CourseGateway courses, FeedbackEnrollmentGateway enrollments,
                                  ApplicationEventPublisher events, @Qualifier(ReviewConfig.CLOCK) Clock clock) {
        this.requests = requests;
        this.submissions = submissions;
        this.courses = courses;
        this.enrollments = enrollments;
        this.events = events;
        this.clock = clock;
    }

    /** My active courses, each with its open request (if any), for the "Request feedback" buttons. */
    public List<TrainerFeedbackCourseResponse> getMyCourses(ReviewActor actor) {
        requireTrainer(actor);
        List<CourseInfo> mine = courses.findActiveByTrainer(actor.userId());
        if (mine.isEmpty()) {
            return List.of();
        }
        Instant now = clock.instant();
        Map<Long, TrainerFeedbackRequest> openByCourse = requests
                .findByCourseIdInAndStatus(mine.stream().map(CourseInfo::courseId).toList(), FeedbackRequestStatus.OPEN)
                .stream().filter(r -> r.isOpenAt(now))
                .collect(Collectors.toMap(TrainerFeedbackRequest::getCourseId, Function.identity(), (a, b) -> a));
        return mine.stream().map(c -> {
            TrainerFeedbackRequest open = openByCourse.get(c.courseId());
            return new TrainerFeedbackCourseResponse(c.courseId(), c.name(),
                    open == null ? null : open.getId(), open == null ? null : open.getClosesAt());
        }).toList();
    }

    @Transactional
    public TeachingFeedbackResponse create(ReviewActor actor, FeedbackRequestCreateRequest body) {
        requireTrainer(actor);
        CourseInfo course = courses.findById(body.courseId()).orElseThrow(() -> new CourseNotFoundException(body.courseId()));
        if (!actor.userId().equals(course.trainerId())) {
            throw new ReviewAccessDeniedException("NOT_COURSE_TRAINER", "You can only request feedback for your own courses");
        }
        Instant now = clock.instant();
        if (body.closesAt() != null && !body.closesAt().toInstant().isAfter(now)) {
            throw new InvalidFeedbackException("INVALID_CLOSE_DATE", "The close date must be in the future.");
        }
        for (TrainerFeedbackRequest existing : requests.findByCourseIdAndStatus(course.courseId(), FeedbackRequestStatus.OPEN)) {
            if (existing.isOpenAt(now)) {
                throw new FeedbackRequestAlreadyOpenException();
            }
            existing.close(existing.getClosesAt()); // its close date passed: record it as closed then
            requests.saveAndFlush(existing);
        }
        TrainerFeedbackRequest saved;
        try {
            saved = requests.saveAndFlush(TrainerFeedbackRequest.builder()
                    .courseId(course.courseId())
                    .trainerId(actor.userId())
                    .status(FeedbackRequestStatus.OPEN)
                    .message(blankToNull(body.message()))
                    .opensAt(OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                    .closesAt(body.closesAt())
                    .build());
        } catch (DataIntegrityViolationException e) {
            throw new FeedbackRequestAlreadyOpenException(); // another request was opened at the same moment
        }
        events.publishEvent(new FeedbackRequestedEvent(saved.getId(), course.courseId(), course.name(), actor.userId(),
                saved.getMessage(), saved.getClosesAt() == null ? null : saved.getClosesAt().toInstant(),
                enrollments.enrolledLearnerIds(course.courseId()), now));
        return toView(saved, course.name(), List.of(), now);
    }

    @Transactional
    public TeachingFeedbackResponse close(ReviewActor actor, Long requestId) {
        requireTrainer(actor);
        TrainerFeedbackRequest request = findOwn(actor, requestId);
        Instant now = clock.instant();
        if (!request.isOpenAt(now)) {
            throw new FeedbackRequestClosedException();
        }
        request.close(OffsetDateTime.ofInstant(now, ZoneOffset.UTC));
        requests.save(request);
        return single(request, now);
    }

    /** Every request of the signed-in trainer, newest first, each with its anonymous results. */
    public List<TeachingFeedbackResponse> getMyRequests(ReviewActor actor) {
        requireTrainer(actor);
        List<TrainerFeedbackRequest> mine = requests.findByTrainerIdOrderByCreatedAtDescIdDesc(actor.userId());
        if (mine.isEmpty()) {
            return List.of();
        }
        Instant now = clock.instant();
        Map<Long, String> names = courses.findNames(mine.stream().map(TrainerFeedbackRequest::getCourseId).distinct().toList());
        Map<Long, List<TrainerFeedbackSubmission>> answers = submissions
                .findByRequestIdInOrderByCreatedAtAscIdAsc(mine.stream().map(TrainerFeedbackRequest::getId).toList())
                .stream().collect(Collectors.groupingBy(TrainerFeedbackSubmission::getRequestId));
        return mine.stream()
                .map(r -> toView(r, names.get(r.getCourseId()), answers.getOrDefault(r.getId(), List.of()), now))
                .toList();
    }

    public TeachingFeedbackResponse getResults(ReviewActor actor, Long requestId) {
        requireTrainer(actor);
        return single(findOwn(actor, requestId), clock.instant());
    }

    private TeachingFeedbackResponse single(TrainerFeedbackRequest request, Instant now) {
        String name = courses.findNames(List.of(request.getCourseId())).get(request.getCourseId());
        return toView(request, name, submissions.findByRequestIdInOrderByCreatedAtAscIdAsc(List.of(request.getId())), now);
    }

    /** The anonymity rule lives here: nothing but the count below 3 answers; never who answered. */
    private static TeachingFeedbackResponse toView(TrainerFeedbackRequest r, String courseName,
                                                   List<TrainerFeedbackSubmission> answers, Instant now) {
        boolean available = answers.size() >= MIN_RESPONSES_FOR_RESULTS;
        List<String> comments = available
                ? answers.stream().map(TrainerFeedbackSubmission::getComment).filter(Objects::nonNull)
                        .map(String::trim).filter(c -> !c.isEmpty()).sorted().toList()
                : List.of();
        return new TeachingFeedbackResponse(r.getId(), r.getCourseId(), courseName, r.effectiveStatus(now), r.getMessage(),
                r.getOpensAt(), r.getClosesAt(), r.effectiveClosedAt(now), answers.size(), MIN_RESPONSES_FOR_RESULTS,
                available, available ? FeedbackAverages.of(answers) : null, comments);
    }

    private TrainerFeedbackRequest findOwn(ReviewActor actor, Long requestId) {
        TrainerFeedbackRequest request = requests.findById(requestId).orElseThrow(() -> new FeedbackRequestNotFoundException(requestId));
        if (!actor.userId().equals(request.getTrainerId())) {
            throw new ReviewAccessDeniedException("NOT_REQUEST_OWNER", "You can only see your own feedback requests");
        }
        return request;
    }

    private static void requireTrainer(ReviewActor actor) {
        if (!actor.isTrainer()) {
            throw new ReviewAccessDeniedException("ROLE_NOT_ALLOWED", "Only trainers can request teaching feedback");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
