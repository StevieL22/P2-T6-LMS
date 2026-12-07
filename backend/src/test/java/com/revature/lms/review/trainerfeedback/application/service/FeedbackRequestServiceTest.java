package com.revature.lms.review.trainerfeedback.application.service;

import com.revature.lms.review.application.service.CourseGateway;
import com.revature.lms.review.application.service.CourseGateway.CourseInfo;
import com.revature.lms.review.exception.CourseNotFoundException;
import com.revature.lms.review.exception.ReviewException;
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
import com.revature.lms.review.trainerfeedback.repository.TrainerFeedbackRequestRepository;
import com.revature.lms.review.trainerfeedback.repository.TrainerFeedbackSubmissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.revature.lms.review.ReviewFixtures.*;
import static com.revature.lms.review.trainerfeedback.TrainerFeedbackFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** FR-M5-20..23: a trainer requests, closes and reads anonymous feedback on their own courses only. */
@ExtendWith(MockitoExtension.class)
class FeedbackRequestServiceTest {

    @Mock
    private TrainerFeedbackRequestRepository requests;
    @Mock
    private TrainerFeedbackSubmissionRepository submissions;
    @Mock
    private CourseGateway courses;
    @Mock
    private FeedbackEnrollmentGateway enrollments;
    @Mock
    private ApplicationEventPublisher events;

    private FeedbackRequestService service;

    private static final CourseInfo SPRING = new CourseInfo(2L, TRAINER_ID, "Spring Boot APIs", true);
    private static final CourseInfo REACT = new CourseInfo(3L, OTHER_TRAINER_ID, "React Basics", true);

    @BeforeEach
    void setUp() {
        service = new FeedbackRequestService(requests, submissions, courses, enrollments, events, CLOCK);
    }

    private void saveReturnsWithId() {
        when(requests.saveAndFlush(any(TrainerFeedbackRequest.class))).thenAnswer(inv -> {
            TrainerFeedbackRequest r = inv.getArgument(0);
            r.setId(REQUEST_ID);
            r.setCreatedAt(r.getOpensAt());
            return r;
        });
    }

    // ---------- create ----------

    @Test
    void trainerRequestsFeedbackOnOwnCourseAndLearnersAreAnnounced() {
        when(courses.findById(COURSE_ID)).thenReturn(Optional.of(COURSE));
        when(requests.findByCourseIdAndStatus(COURSE_ID, FeedbackRequestStatus.OPEN)).thenReturn(List.of());
        when(enrollments.enrolledLearnerIds(COURSE_ID)).thenReturn(List.of(LEARNER_ID, OTHER_LEARNER_ID));
        saveReturnsWithId();

        TeachingFeedbackResponse created = service.create(TRAINER,
                new FeedbackRequestCreateRequest(COURSE_ID, "  Please rate week 1  ", NOW_ODT.plusDays(7)));

        assertThat(created.requestId()).isEqualTo(REQUEST_ID);
        assertThat(created.courseName()).isEqualTo("Java Fundamentals");
        assertThat(created.status()).isEqualTo(FeedbackRequestStatus.OPEN);
        assertThat(created.message()).isEqualTo("Please rate week 1");
        assertThat(created.opensAt()).isEqualTo(NOW_ODT);
        assertThat(created.closesAt()).isEqualTo(NOW_ODT.plusDays(7));
        assertThat(created.responseCount()).isZero();
        assertThat(created.minimumResponses()).isEqualTo(3);
        assertThat(created.resultsAvailable()).isFalse();
        assertThat(created.averages()).isNull();
        assertThat(created.comments()).isEmpty();

        ArgumentCaptor<FeedbackRequestedEvent> event = ArgumentCaptor.forClass(FeedbackRequestedEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue()).isEqualTo(new FeedbackRequestedEvent(REQUEST_ID, COURSE_ID, "Java Fundamentals", TRAINER_ID,
                "Please rate week 1", NOW_ODT.plusDays(7).toInstant(), List.of(LEARNER_ID, OTHER_LEARNER_ID), NOW));
    }

    @Test
    void blankMessageAndNoCloseDateAreAllowed() {
        when(courses.findById(COURSE_ID)).thenReturn(Optional.of(COURSE));
        when(requests.findByCourseIdAndStatus(COURSE_ID, FeedbackRequestStatus.OPEN)).thenReturn(List.of());
        saveReturnsWithId();

        TeachingFeedbackResponse created = service.create(TRAINER, new FeedbackRequestCreateRequest(COURSE_ID, "   ", null));

        assertThat(created.message()).isNull();
        assertThat(created.closesAt()).isNull();
    }

    @Test
    void onlyOneOpenRequestPerCourse() {
        when(courses.findById(COURSE_ID)).thenReturn(Optional.of(COURSE));
        when(requests.findByCourseIdAndStatus(COURSE_ID, FeedbackRequestStatus.OPEN)).thenReturn(List.of(openRequest()));

        assertThatThrownBy(() -> service.create(TRAINER, new FeedbackRequestCreateRequest(COURSE_ID, null, null)))
                .isInstanceOf(FeedbackRequestAlreadyOpenException.class)
                .extracting("status", "code").containsExactly(HttpStatus.CONFLICT, "FEEDBACK_REQUEST_ALREADY_OPEN");
        verify(requests, never()).saveAndFlush(any());
        verifyNoInteractions(events);
    }

    @Test
    void anOpenRequestWhoseCloseDatePassedIsClosedFirst() {
        TrainerFeedbackRequest expired = openRequest();
        expired.setClosesAt(NOW_ODT.minusHours(1));
        when(courses.findById(COURSE_ID)).thenReturn(Optional.of(COURSE));
        when(requests.findByCourseIdAndStatus(COURSE_ID, FeedbackRequestStatus.OPEN)).thenReturn(List.of(expired));
        saveReturnsWithId();

        service.create(TRAINER, new FeedbackRequestCreateRequest(COURSE_ID, null, null));

        assertThat(expired.getStatus()).isEqualTo(FeedbackRequestStatus.CLOSED);
        assertThat(expired.getClosedAt()).isEqualTo(NOW_ODT.minusHours(1));
    }

    @Test
    void aRaceOnTheOneOpenRuleIsStillAConflict() {
        when(courses.findById(COURSE_ID)).thenReturn(Optional.of(COURSE));
        when(requests.findByCourseIdAndStatus(COURSE_ID, FeedbackRequestStatus.OPEN)).thenReturn(List.of());
        when(requests.saveAndFlush(any(TrainerFeedbackRequest.class))).thenThrow(new DataIntegrityViolationException("uq"));

        assertThatThrownBy(() -> service.create(TRAINER, new FeedbackRequestCreateRequest(COURSE_ID, null, null)))
                .isInstanceOf(FeedbackRequestAlreadyOpenException.class);
    }

    @Test
    void closeDateMustBeInTheFuture() {
        when(courses.findById(COURSE_ID)).thenReturn(Optional.of(COURSE));

        ReviewException e = catchThrowableOfType(ReviewException.class,
                () -> service.create(TRAINER, new FeedbackRequestCreateRequest(COURSE_ID, null, NOW_ODT)));

        assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(e.getCode()).isEqualTo("INVALID_CLOSE_DATE");
    }

    @Test
    void anotherTrainersCourseIsForbiddenAndAMissingCourseIsNotFound() {
        when(courses.findById(3L)).thenReturn(Optional.of(REACT));
        when(courses.findById(99L)).thenReturn(Optional.empty());

        ReviewException forbidden = catchThrowableOfType(ReviewException.class,
                () -> service.create(TRAINER, new FeedbackRequestCreateRequest(3L, null, null)));
        assertThat(forbidden.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(forbidden.getCode()).isEqualTo("NOT_COURSE_TRAINER");

        assertThatThrownBy(() -> service.create(TRAINER, new FeedbackRequestCreateRequest(99L, null, null)))
                .isInstanceOf(CourseNotFoundException.class);
    }

    @Test
    void onlyTrainersUseTheTrainerSide() {
        for (var actor : List.of(ADMIN, LEARNER)) {
            ReviewException e = catchThrowableOfType(ReviewException.class,
                    () -> service.create(actor, new FeedbackRequestCreateRequest(COURSE_ID, null, null)));
            assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(e.getCode()).isEqualTo("ROLE_NOT_ALLOWED");
            assertThatThrownBy(() -> service.getMyRequests(actor)).isInstanceOf(ReviewException.class);
            assertThatThrownBy(() -> service.getMyCourses(actor)).isInstanceOf(ReviewException.class);
            assertThatThrownBy(() -> service.getResults(actor, REQUEST_ID)).isInstanceOf(ReviewException.class);
            assertThatThrownBy(() -> service.close(actor, REQUEST_ID)).isInstanceOf(ReviewException.class);
        }
        verifyNoInteractions(requests, courses);
    }

    // ---------- my courses ----------

    @Test
    void myCoursesShowWhichOneHasAnOpenRequest() {
        TrainerFeedbackRequest expiredOnSpring = request(301L, 2L, TRAINER_ID, FeedbackRequestStatus.OPEN, NOW_ODT.minusDays(9));
        expiredOnSpring.setClosesAt(NOW_ODT.minusDays(1));
        TrainerFeedbackRequest open = openRequest();
        open.setClosesAt(NOW_ODT.plusDays(3));
        when(courses.findActiveByTrainer(TRAINER_ID)).thenReturn(List.of(COURSE, SPRING));
        when(requests.findByCourseIdInAndStatus(List.of(COURSE_ID, 2L), FeedbackRequestStatus.OPEN))
                .thenReturn(List.of(open, expiredOnSpring));

        List<TrainerFeedbackCourseResponse> list = service.getMyCourses(TRAINER);

        assertThat(list).containsExactly(
                new TrainerFeedbackCourseResponse(COURSE_ID, "Java Fundamentals", REQUEST_ID, NOW_ODT.plusDays(3)),
                new TrainerFeedbackCourseResponse(2L, "Spring Boot APIs", null, null));
    }

    @Test
    void aTrainerWithoutCoursesHasAnEmptyList() {
        when(courses.findActiveByTrainer(TRAINER_ID)).thenReturn(List.of());

        assertThat(service.getMyCourses(TRAINER)).isEmpty();
        verifyNoInteractions(requests);
    }

    // ---------- results ----------

    @Test
    void belowThreeAnswersNothingButTheCountIsShown() {
        when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(openRequest()));
        when(courses.findNames(List.of(COURSE_ID))).thenReturn(Map.of(COURSE_ID, "Java Fundamentals"));
        when(submissions.findByRequestIdInOrderByCreatedAtAscIdAsc(List.of(REQUEST_ID)))
                .thenReturn(List.of(answer(1, REQUEST_ID, LEARNER_ID, 2, 2, 2, 2, 2, "Too fast")));

        TeachingFeedbackResponse results = service.getResults(TRAINER, REQUEST_ID);

        assertThat(results.responseCount()).isEqualTo(1);
        assertThat(results.resultsAvailable()).isFalse();
        assertThat(results.averages()).isNull();
        assertThat(results.comments()).isEmpty();
    }

    @Test
    void fromThreeAnswersTheTrainerSeesAveragesAndAnonymousCommentsInNoParticularOrder() {
        when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(openRequest()));
        when(courses.findNames(List.of(COURSE_ID))).thenReturn(Map.of(COURSE_ID, "Java Fundamentals"));
        List<TrainerFeedbackSubmission> answers = List.of(
                answer(1, REQUEST_ID, LEARNER_ID, 5, 5, 4, 5, 5, "Very clear"),
                answer(2, REQUEST_ID, OTHER_LEARNER_ID, 4, 4, 3, null, 4, "  "),
                answer(3, REQUEST_ID, 9L, 4, 5, 3, 4, 4, "A bit fast"));
        when(submissions.findByRequestIdInOrderByCreatedAtAscIdAsc(List.of(REQUEST_ID))).thenReturn(answers);

        TeachingFeedbackResponse results = service.getResults(TRAINER, REQUEST_ID);

        assertThat(results.resultsAvailable()).isTrue();
        assertThat(results.averages().overall()).isEqualTo(4.3);
        assertThat(results.averages().helpfulness()).isEqualTo(4.5);
        assertThat(results.comments()).containsExactly("A bit fast", "Very clear"); // sorted, blanks dropped
    }

    @Test
    void anotherTrainersRequestIsForbiddenAndAMissingOneIsNotFound() {
        when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(openRequest()));
        when(requests.findById(999L)).thenReturn(Optional.empty());

        ReviewException e = catchThrowableOfType(ReviewException.class, () -> service.getResults(OTHER_TRAINER, REQUEST_ID));
        assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(e.getCode()).isEqualTo("NOT_REQUEST_OWNER");
        assertThatThrownBy(() -> service.getResults(TRAINER, 999L))
                .isInstanceOf(FeedbackRequestNotFoundException.class)
                .extracting("status", "code").containsExactly(HttpStatus.NOT_FOUND, "FEEDBACK_REQUEST_NOT_FOUND");
        verifyNoInteractions(submissions);
    }

    @Test
    void myRequestsListEveryRequestNewestFirstWithItsOwnResults() {
        TrainerFeedbackRequest closed = request(299L, 2L, TRAINER_ID, FeedbackRequestStatus.CLOSED, NOW_ODT.minusDays(30));
        when(requests.findByTrainerIdOrderByCreatedAtDescIdDesc(TRAINER_ID)).thenReturn(List.of(openRequest(), closed));
        when(courses.findNames(List.of(COURSE_ID, 2L))).thenReturn(Map.of(COURSE_ID, "Java Fundamentals", 2L, "Spring Boot APIs"));
        when(submissions.findByRequestIdInOrderByCreatedAtAscIdAsc(List.of(REQUEST_ID, 299L))).thenReturn(List.of(
                answer(1, 299L, LEARNER_ID, 2), answer(2, 299L, OTHER_LEARNER_ID, 3), answer(3, 299L, 9L, 3),
                answer(4, REQUEST_ID, LEARNER_ID, 5)));

        List<TeachingFeedbackResponse> list = service.getMyRequests(TRAINER);

        assertThat(list).extracting(TeachingFeedbackResponse::requestId).containsExactly(REQUEST_ID, 299L);
        assertThat(list.get(0).responseCount()).isEqualTo(1);
        assertThat(list.get(0).resultsAvailable()).isFalse();
        assertThat(list.get(1).courseName()).isEqualTo("Spring Boot APIs");
        assertThat(list.get(1).status()).isEqualTo(FeedbackRequestStatus.CLOSED);
        assertThat(list.get(1).averages().overall()).isEqualTo(2.7);
    }

    @Test
    void aTrainerWithoutRequestsHasAnEmptyList() {
        when(requests.findByTrainerIdOrderByCreatedAtDescIdDesc(TRAINER_ID)).thenReturn(List.of());

        assertThat(service.getMyRequests(TRAINER)).isEmpty();
        verifyNoInteractions(submissions);
    }

    // ---------- close ----------

    @Test
    void trainerClosesOwnOpenRequestEarly() {
        TrainerFeedbackRequest open = openRequest();
        when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(open));
        when(requests.save(open)).thenReturn(open);
        when(courses.findNames(List.of(COURSE_ID))).thenReturn(Map.of(COURSE_ID, "Java Fundamentals"));
        when(submissions.findByRequestIdInOrderByCreatedAtAscIdAsc(List.of(REQUEST_ID))).thenReturn(List.of());

        TeachingFeedbackResponse closed = service.close(TRAINER, REQUEST_ID);

        assertThat(closed.status()).isEqualTo(FeedbackRequestStatus.CLOSED);
        assertThat(closed.closedAt()).isEqualTo(NOW_ODT);
        assertThat(open.getStatus()).isEqualTo(FeedbackRequestStatus.CLOSED);
    }

    @Test
    void closingAClosedOrExpiredRequestIsAConflict() {
        TrainerFeedbackRequest expired = openRequest();
        expired.setClosesAt(NOW_ODT.minusMinutes(1));
        when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.close(TRAINER, REQUEST_ID))
                .isInstanceOf(FeedbackRequestClosedException.class)
                .extracting("status", "code").containsExactly(HttpStatus.CONFLICT, "FEEDBACK_REQUEST_CLOSED");
        verify(requests, never()).save(any());
    }

    @Test
    void closingAnotherTrainersRequestIsForbidden() {
        when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(openRequest()));

        ReviewException e = catchThrowableOfType(ReviewException.class, () -> service.close(OTHER_TRAINER, REQUEST_ID));

        assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(requests, never()).save(any());
    }
}
