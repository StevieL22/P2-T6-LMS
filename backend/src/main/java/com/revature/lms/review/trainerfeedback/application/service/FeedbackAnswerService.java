package com.revature.lms.review.trainerfeedback.application.service;

import com.revature.lms.review.application.service.CourseGateway;
import com.revature.lms.review.application.service.ReviewActor;
import com.revature.lms.review.application.service.ReviewerDirectory;
import com.revature.lms.review.config.ReviewConfig;
import com.revature.lms.review.exception.ReviewAccessDeniedException;
import com.revature.lms.review.trainerfeedback.application.dto.FeedbackSubmissionRequest;
import com.revature.lms.review.trainerfeedback.application.dto.FeedbackThanksResponse;
import com.revature.lms.review.trainerfeedback.application.dto.LearnerFeedbackRequestResponse;
import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackRequest;
import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackSubmission;
import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackRequestStatus;
import com.revature.lms.review.trainerfeedback.exception.DuplicateFeedbackException;
import com.revature.lms.review.trainerfeedback.exception.FeedbackRequestClosedException;
import com.revature.lms.review.trainerfeedback.exception.FeedbackRequestNotFoundException;
import com.revature.lms.review.trainerfeedback.exception.InvalidFeedbackException;
import com.revature.lms.review.trainerfeedback.repository.TrainerFeedbackRequestRepository;
import com.revature.lms.review.trainerfeedback.repository.TrainerFeedbackSubmissionRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Learner side of trainer feedback (FR-M5-24/25): learners ACTIVE or COMPLETED in the course see its open
 * request and answer it once. Learners can never read results - this service has no method for that.
 */
@Service
@Transactional(readOnly = true)
public class FeedbackAnswerService {

    private final TrainerFeedbackRequestRepository requests;
    private final TrainerFeedbackSubmissionRepository submissions;
    private final CourseGateway courses;
    private final FeedbackEnrollmentGateway enrollments;
    private final ReviewerDirectory names;
    private final Clock clock;

    public FeedbackAnswerService(TrainerFeedbackRequestRepository requests, TrainerFeedbackSubmissionRepository submissions,
                                 CourseGateway courses, FeedbackEnrollmentGateway enrollments, ReviewerDirectory names,
                                 @Qualifier(ReviewConfig.CLOCK) Clock clock) {
        this.requests = requests;
        this.submissions = submissions;
        this.courses = courses;
        this.enrollments = enrollments;
        this.names = names;
        this.clock = clock;
    }

    /** Open requests on my courses, newest first, with "answered" so the page can thank instead of ask again. */
    public List<LearnerFeedbackRequestResponse> getMyOpenRequests(ReviewActor actor) {
        requireLearner(actor);
        List<Long> courseIds = enrollments.enrolledCourseIds(actor.userId());
        if (courseIds.isEmpty()) {
            return List.of();
        }
        Instant now = clock.instant();
        List<TrainerFeedbackRequest> open = requests.findByCourseIdInAndStatus(courseIds, FeedbackRequestStatus.OPEN).stream()
                .filter(r -> r.isOpenAt(now))
                .sorted(Comparator.comparing(TrainerFeedbackRequest::getCreatedAt).reversed())
                .toList();
        if (open.isEmpty()) {
            return List.of();
        }
        Set<Long> answered = new HashSet<>(submissions.findAnsweredRequestIds(actor.userId(),
                open.stream().map(TrainerFeedbackRequest::getId).toList()));
        Map<Long, String> courseNames = courses.findNames(open.stream().map(TrainerFeedbackRequest::getCourseId).distinct().toList());
        Map<Long, String> trainerNames = names.displayNames(open.stream().map(TrainerFeedbackRequest::getTrainerId).distinct().toList());
        return open.stream().map(r -> new LearnerFeedbackRequestResponse(r.getId(), r.getCourseId(), courseNames.get(r.getCourseId()),
                trainerNames.get(r.getTrainerId()), r.getMessage(), r.getClosesAt(), answered.contains(r.getId()))).toList();
    }

    @Transactional
    public FeedbackThanksResponse submit(ReviewActor actor, Long requestId, FeedbackSubmissionRequest body) {
        requireLearner(actor);
        TrainerFeedbackRequest request = requests.findById(requestId).orElseThrow(() -> new FeedbackRequestNotFoundException(requestId));
        if (!enrollments.isEnrolled(actor.userId(), request.getCourseId())) {
            throw new ReviewAccessDeniedException("NOT_ENROLLED_IN_COURSE", "Only learners of this course can answer this request");
        }
        Instant now = clock.instant();
        if (!request.isOpenAt(now)) {
            throw new FeedbackRequestClosedException();
        }
        validate(body);
        if (submissions.existsByRequestIdAndLearnerId(requestId, actor.userId())) {
            throw new DuplicateFeedbackException();
        }
        String comment = body.comment() == null || body.comment().isBlank() ? null : body.comment().trim();
        try {
            submissions.saveAndFlush(TrainerFeedbackSubmission.builder()
                    .requestId(requestId)
                    .learnerId(actor.userId())
                    .overallRating(body.overall())
                    .clarityRating(body.clarity())
                    .paceRating(body.pace())
                    .helpfulnessRating(body.helpfulness())
                    .engagementRating(body.engagement())
                    .comment(comment)
                    .createdAt(OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                    .build());
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateFeedbackException(); // same learner, same moment, second tab
        }
        String courseName = courses.findNames(List.of(request.getCourseId())).get(request.getCourseId());
        return new FeedbackThanksResponse(requestId, courseName, TrainerFeedbackRules.THANKS_MESSAGE);
    }

    /** Same rules as the DTO annotations, so the service is safe even when called without @Valid. */
    private static void validate(FeedbackSubmissionRequest body) {
        if (body.overall() == null) {
            throw new InvalidFeedbackException("INVALID_RATING", "Overall rating is required.");
        }
        boolean outOfRange = Stream.of(body.overall(), body.clarity(), body.pace(), body.helpfulness(), body.engagement())
                .anyMatch(r -> r != null && (r < 1 || r > 5));
        if (outOfRange) {
            throw new InvalidFeedbackException("INVALID_RATING", "Ratings are 1 to 5.");
        }
        if (body.comment() != null && body.comment().trim().length() > TrainerFeedbackSubmission.MAX_COMMENT_LENGTH) {
            throw new InvalidFeedbackException("COMMENT_TOO_LONG", "Comment must be 1000 characters or fewer.");
        }
    }

    private static void requireLearner(ReviewActor actor) {
        if (!actor.isLearner()) {
            throw new ReviewAccessDeniedException("ROLE_NOT_ALLOWED", "Only learners answer feedback requests");
        }
    }
}
