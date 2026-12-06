package com.revature.lms.review.trainerfeedback.application.service;

import com.revature.lms.review.application.service.CourseGateway;
import com.revature.lms.review.application.service.CourseGateway.CourseInfo;
import com.revature.lms.review.application.service.ReviewActor;
import com.revature.lms.review.config.ReviewConfig;
import com.revature.lms.review.exception.ReviewAccessDeniedException;
import com.revature.lms.review.trainerfeedback.application.dto.AdminFeedbackAnswerResponse;
import com.revature.lms.review.trainerfeedback.application.dto.AdminFeedbackRequestResponse;
import com.revature.lms.review.trainerfeedback.application.dto.CategoryAverages;
import com.revature.lms.review.trainerfeedback.application.dto.TrainerInsightDetailResponse;
import com.revature.lms.review.trainerfeedback.application.dto.TrainerInsightResponse;
import com.revature.lms.review.trainerfeedback.application.service.FeedbackPeopleDirectory.Person;
import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackRequest;
import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackSubmission;
import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackTrend;
import com.revature.lms.review.trainerfeedback.exception.InvalidFeedbackException;
import com.revature.lms.review.trainerfeedback.exception.TrainerNotFoundException;
import com.revature.lms.review.trainerfeedback.repository.TrainerFeedbackRequestRepository;
import com.revature.lms.review.trainerfeedback.repository.TrainerFeedbackSubmissionRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.revature.lms.review.trainerfeedback.application.service.TrainerFeedbackRules.MIN_RESPONSES_FOR_RESULTS;
import static com.revature.lms.review.trainerfeedback.application.service.TrainerFeedbackRules.NEEDS_ATTENTION_BELOW;

/**
 * Admin "Trainer insights" (FR-M5-26/27), READ-ONLY: every trainer's averages, trend and a "Needs attention"
 * flag, and a trainer's detail with every answer and who wrote it (for abuse cases). There is deliberately no
 * method that edits or deletes feedback, and no discipline action - it only informs the admin's decision.
 * Data volumes are small (a few requests per course), so filtering and averaging happen in Java.
 */
@Service
@Transactional(readOnly = true)
public class TrainerInsightsService {

    private final TrainerFeedbackRequestRepository requests;
    private final TrainerFeedbackSubmissionRepository submissions;
    private final CourseGateway courses;
    private final FeedbackPeopleDirectory people;
    private final Clock clock;

    public TrainerInsightsService(TrainerFeedbackRequestRepository requests, TrainerFeedbackSubmissionRepository submissions,
                                  CourseGateway courses, FeedbackPeopleDirectory people,
                                  @Qualifier(ReviewConfig.CLOCK) Clock clock) {
        this.requests = requests;
        this.submissions = submissions;
        this.courses = courses;
        this.people = people;
        this.clock = clock;
    }

    /** One row per trainer (course owners + anyone who asked), flagged first, then by name. */
    public List<TrainerInsightResponse> getInsights(ReviewActor actor, Long courseId, LocalDate from, LocalDate to,
                                                    boolean flaggedOnly) {
        requireAdmin(actor);
        checkRange(from, to);
        List<CourseInfo> allCourses = courses.findAllActive();
        List<TrainerFeedbackRequest> matching = filter(requests.findAllByOrderByCreatedAtDescIdDesc(), courseId, from, to);

        Set<Long> trainerIds = new LinkedHashSet<>();
        allCourses.stream().filter(c -> courseId == null || c.courseId().equals(courseId))
                .forEach(c -> trainerIds.add(c.trainerId()));
        matching.forEach(r -> trainerIds.add(r.getTrainerId()));

        Map<Long, List<TrainerFeedbackSubmission>> answers = answersByRequest(matching);
        Map<Long, Person> names = people.find(trainerIds);
        return trainerIds.stream()
                .map(id -> row(id, names, allCourses, matching.stream().filter(r -> r.getTrainerId().equals(id)).toList(), answers))
                .filter(row -> !flaggedOnly || row.needsAttention())
                .sorted(Comparator.comparing(TrainerInsightResponse::needsAttention).reversed()
                        .thenComparing(TrainerInsightResponse::trainerName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public TrainerInsightDetailResponse getTrainerDetail(ReviewActor actor, Long trainerId, Long courseId, LocalDate from,
                                                         LocalDate to) {
        requireAdmin(actor);
        checkRange(from, to);
        List<CourseInfo> allCourses = courses.findAllActive();
        List<TrainerFeedbackRequest> all = requests.findAllByOrderByCreatedAtDescIdDesc();
        Map<Long, Person> trainer = people.find(List.of(trainerId));
        boolean known = trainer.containsKey(trainerId)
                || allCourses.stream().anyMatch(c -> c.trainerId().equals(trainerId))
                || all.stream().anyMatch(r -> r.getTrainerId().equals(trainerId));
        if (!known) {
            throw new TrainerNotFoundException(trainerId);
        }
        List<TrainerFeedbackRequest> theirs = filter(all, courseId, from, to).stream()
                .filter(r -> r.getTrainerId().equals(trainerId)).toList();
        Map<Long, List<TrainerFeedbackSubmission>> answers = answersByRequest(theirs);
        TrainerInsightResponse summary = row(trainerId, trainer, allCourses, theirs, answers);

        Map<Long, Person> learners = people.find(answers.values().stream().flatMap(List::stream)
                .map(TrainerFeedbackSubmission::getLearnerId).distinct().toList());
        Map<Long, String> courseNames = theirs.isEmpty() ? Map.of()
                : courses.findNames(theirs.stream().map(TrainerFeedbackRequest::getCourseId).distinct().toList());
        Instant now = clock.instant();
        List<AdminFeedbackRequestResponse> detail = theirs.stream().map(r -> {
            List<TrainerFeedbackSubmission> list = answers.getOrDefault(r.getId(), List.of());
            return new AdminFeedbackRequestResponse(r.getId(), r.getCourseId(), courseNames.get(r.getCourseId()),
                    r.effectiveStatus(now), r.getMessage(), r.getOpensAt(), r.getClosesAt(), r.effectiveClosedAt(now),
                    r.getCreatedAt(), list.size(), FeedbackAverages.of(list),
                    list.stream().map(a -> answer(a, learners.get(a.getLearnerId()))).toList());
        }).toList();
        return new TrainerInsightDetailResponse(summary, detail);
    }

    private static AdminFeedbackAnswerResponse answer(TrainerFeedbackSubmission a, Person learner) {
        return new AdminFeedbackAnswerResponse(a.getId(), a.getLearnerId(),
                learner == null ? "Learner #" + a.getLearnerId() : learner.fullName(),
                learner == null ? null : learner.email(),
                a.getOverallRating(), a.getClarityRating(), a.getPaceRating(), a.getHelpfulnessRating(),
                a.getEngagementRating(), a.getComment(), a.getCreatedAt());
    }

    /** requestsOfTrainer: newest first. */
    private static TrainerInsightResponse row(Long trainerId, Map<Long, Person> names, List<CourseInfo> allCourses,
                                              List<TrainerFeedbackRequest> requestsOfTrainer,
                                              Map<Long, List<TrainerFeedbackSubmission>> answers) {
        List<TrainerFeedbackSubmission> all = requestsOfTrainer.stream()
                .flatMap(r -> answers.getOrDefault(r.getId(), List.of()).stream()).toList();
        CategoryAverages averages = FeedbackAverages.of(all);

        // trend: latest request with answers vs the one before it
        List<Double> perRequest = requestsOfTrainer.stream()
                .map(r -> FeedbackAverages.rawOverall(answers.getOrDefault(r.getId(), List.of())))
                .filter(a -> a != null).toList();
        FeedbackTrend trend = FeedbackTrend.NONE;
        Double delta = null;
        if (perRequest.size() >= 2) {
            delta = FeedbackAverages.round(perRequest.get(0) - perRequest.get(1));
            trend = delta > 0 ? FeedbackTrend.UP : delta < 0 ? FeedbackTrend.DOWN : FeedbackTrend.SAME;
        }
        boolean needsAttention = all.size() >= MIN_RESPONSES_FOR_RESULTS && averages.overall() != null
                && averages.overall() < NEEDS_ATTENTION_BELOW;
        Person person = names.get(trainerId);
        return new TrainerInsightResponse(trainerId, person == null ? "Trainer #" + trainerId : person.fullName(),
                (int) allCourses.stream().filter(c -> c.trainerId().equals(trainerId)).count(),
                requestsOfTrainer.size(), all.size(), averages,
                requestsOfTrainer.isEmpty() ? null : requestsOfTrainer.get(0).getCreatedAt(),
                trend, delta, needsAttention);
    }

    private Map<Long, List<TrainerFeedbackSubmission>> answersByRequest(List<TrainerFeedbackRequest> list) {
        if (list.isEmpty()) {
            return Map.of();
        }
        return submissions.findByRequestIdInOrderByCreatedAtAscIdAsc(list.stream().map(TrainerFeedbackRequest::getId).toList())
                .stream().collect(Collectors.groupingBy(TrainerFeedbackSubmission::getRequestId));
    }

    /** Course filter, and request creation date between from and to (whole days, UTC, both included). */
    private static List<TrainerFeedbackRequest> filter(List<TrainerFeedbackRequest> list, Long courseId, LocalDate from, LocalDate to) {
        OffsetDateTime start = from == null ? null : from.atStartOfDay().atOffset(ZoneOffset.UTC);
        OffsetDateTime end = to == null ? null : to.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC);
        return list.stream()
                .filter(r -> courseId == null || r.getCourseId().equals(courseId))
                .filter(r -> start == null || !r.getCreatedAt().isBefore(start))
                .filter(r -> end == null || r.getCreatedAt().isBefore(end))
                .toList();
    }

    private static void checkRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidFeedbackException("INVALID_DATE_RANGE", "'from' must be on or before 'to'.");
        }
    }

    private static void requireAdmin(ReviewActor actor) {
        if (!actor.isAdmin()) {
            throw new ReviewAccessDeniedException("ROLE_NOT_ALLOWED", "Only admins can see trainer insights");
        }
    }
}
