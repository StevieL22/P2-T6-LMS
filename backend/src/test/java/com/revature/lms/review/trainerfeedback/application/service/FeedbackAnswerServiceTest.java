package com.revature.lms.review.trainerfeedback.application.service;

import com.revature.lms.review.application.service.CourseGateway;
import com.revature.lms.review.application.service.ReviewerDirectory;
import com.revature.lms.review.exception.ReviewException;
import com.revature.lms.review.trainerfeedback.application.dto.FeedbackSubmissionRequest;
import com.revature.lms.review.trainerfeedback.application.dto.FeedbackThanksResponse;
import com.revature.lms.review.trainerfeedback.application.dto.LearnerFeedbackRequestResponse;
import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackRequest;
import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackSubmission;
import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackRequestStatus;
import com.revature.lms.review.trainerfeedback.exception.DuplicateFeedbackException;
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

/** FR-M5-24/25: enrolled learners (ACTIVE or COMPLETED) see open requests and answer each one once. */
@ExtendWith(MockitoExtension.class)
class FeedbackAnswerServiceTest {

    @Mock
    private TrainerFeedbackRequestRepository requests;
    @Mock
    private TrainerFeedbackSubmissionRepository submissions;
    @Mock
    private CourseGateway courses;
    @Mock
    private FeedbackEnrollmentGateway enrollments;
    @Mock
    private ReviewerDirectory trainerNames;

    private FeedbackAnswerService service;

    private static final FeedbackSubmissionRequest GOOD = new FeedbackSubmissionRequest(5, 4, 3, null, 5, "  Great examples  ");

    @BeforeEach
    void setUp() {
        service = new FeedbackAnswerService(requests, submissions, courses, enrollments, trainerNames, CLOCK);
    }

    // ---------- list ----------

    @Test
    void learnerSeesOpenRequestsOfTheirCoursesAndWhichOnesTheyAnswered() {
        TrainerFeedbackRequest java = openRequest();
        java.setClosesAt(NOW_ODT.plusDays(2));
        TrainerFeedbackRequest react = request(301L, 3L, OTHER_TRAINER_ID, FeedbackRequestStatus.OPEN, NOW_ODT.minusDays(1));
        TrainerFeedbackRequest expired = request(302L, 2L, TRAINER_ID, FeedbackRequestStatus.OPEN, NOW_ODT.minusDays(10));
        expired.setClosesAt(NOW_ODT.minusDays(3));
        when(enrollments.enrolledCourseIds(LEARNER_ID)).thenReturn(List.of(COURSE_ID, 2L, 3L));
        when(requests.findByCourseIdInAndStatus(List.of(COURSE_ID, 2L, 3L), FeedbackRequestStatus.OPEN))
                .thenReturn(List.of(java, react, expired));
        when(submissions.findAnsweredRequestIds(LEARNER_ID, List.of(301L, REQUEST_ID))).thenReturn(List.of(REQUEST_ID));
        when(courses.findNames(List.of(3L, COURSE_ID))).thenReturn(Map.of(COURSE_ID, "Java Fundamentals", 3L, "React Basics"));
        when(trainerNames.displayNames(List.of(OTHER_TRAINER_ID, TRAINER_ID)))
                .thenReturn(Map.of(TRAINER_ID, "Tara T.", OTHER_TRAINER_ID, "Omar O."));

        List<LearnerFeedbackRequestResponse> list = service.getMyOpenRequests(LEARNER);

        assertThat(list).containsExactly(
                new LearnerFeedbackRequestResponse(301L, 3L, "React Basics", "Omar O.", "How is my teaching?", null, false),
                new LearnerFeedbackRequestResponse(REQUEST_ID, COURSE_ID, "Java Fundamentals", "Tara T.", "How is my teaching?",
                        NOW_ODT.plusDays(2), true));
    }

    @Test
    void noCoursesOrNoOpenRequestsMeansAnEmptyList() {
        when(enrollments.enrolledCourseIds(LEARNER_ID)).thenReturn(List.of());
        assertThat(service.getMyOpenRequests(LEARNER)).isEmpty();
        verifyNoInteractions(requests);

        when(enrollments.enrolledCourseIds(OTHER_LEARNER_ID)).thenReturn(List.of(COURSE_ID));
        when(requests.findByCourseIdInAndStatus(List.of(COURSE_ID), FeedbackRequestStatus.OPEN)).thenReturn(List.of());
        assertThat(service.getMyOpenRequests(OTHER_LEARNER)).isEmpty();
        verifyNoInteractions(submissions);
    }

    @Test
    void onlyLearnersAnswer() {
        for (var actor : List.of(ADMIN, TRAINER)) {
            ReviewException e = catchThrowableOfType(ReviewException.class, () -> service.getMyOpenRequests(actor));
            assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(e.getCode()).isEqualTo("ROLE_NOT_ALLOWED");
            assertThatThrownBy(() -> service.submit(actor, REQUEST_ID, GOOD)).isInstanceOf(ReviewException.class);
        }
        verifyNoInteractions(requests, submissions, enrollments);
    }

    // ---------- submit ----------

    @Test
    void enrolledLearnerAnswersOnceAndIsThanked() {
        when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(openRequest()));
        when(enrollments.isEnrolled(LEARNER_ID, COURSE_ID)).thenReturn(true);
        when(submissions.existsByRequestIdAndLearnerId(REQUEST_ID, LEARNER_ID)).thenReturn(false);
        when(submissions.saveAndFlush(any(TrainerFeedbackSubmission.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courses.findNames(List.of(COURSE_ID))).thenReturn(Map.of(COURSE_ID, "Java Fundamentals"));

        FeedbackThanksResponse thanks = service.submit(LEARNER, REQUEST_ID, GOOD);

        assertThat(thanks).isEqualTo(new FeedbackThanksResponse(REQUEST_ID, "Java Fundamentals",
                "Thanks, your feedback is anonymous to your trainer."));
        ArgumentCaptor<TrainerFeedbackSubmission> saved = ArgumentCaptor.forClass(TrainerFeedbackSubmission.class);
        verify(submissions).saveAndFlush(saved.capture());
        TrainerFeedbackSubmission s = saved.getValue();
        assertThat(s.getRequestId()).isEqualTo(REQUEST_ID);
        assertThat(s.getLearnerId()).isEqualTo(LEARNER_ID);
        assertThat(s.getOverallRating()).isEqualTo(5);
        assertThat(s.getClarityRating()).isEqualTo(4);
        assertThat(s.getPaceRating()).isEqualTo(3);
        assertThat(s.getHelpfulnessRating()).isNull();
        assertThat(s.getEngagementRating()).isEqualTo(5);
        assertThat(s.getComment()).isEqualTo("Great examples");
        assertThat(s.getCreatedAt()).isEqualTo(NOW_ODT);
    }

    @Test
    void blankCommentIsStoredAsNoComment() {
        when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(openRequest()));
        when(enrollments.isEnrolled(LEARNER_ID, COURSE_ID)).thenReturn(true);
        when(submissions.saveAndFlush(any(TrainerFeedbackSubmission.class))).thenAnswer(inv -> inv.getArgument(0));

        service.submit(LEARNER, REQUEST_ID, new FeedbackSubmissionRequest(3, null, null, null, null, "   "));

        ArgumentCaptor<TrainerFeedbackSubmission> saved = ArgumentCaptor.forClass(TrainerFeedbackSubmission.class);
        verify(submissions).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getComment()).isNull();
    }

    @Test
    void notEnrolledIsForbidden() {
        when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(openRequest()));
        when(enrollments.isEnrolled(LEARNER_ID, COURSE_ID)).thenReturn(false);

        ReviewException e = catchThrowableOfType(ReviewException.class, () -> service.submit(LEARNER, REQUEST_ID, GOOD));

        assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(e.getCode()).isEqualTo("NOT_ENROLLED_IN_COURSE");
        verify(submissions, never()).saveAndFlush(any());
    }

    @Test
    void closedOrExpiredRequestIsAConflict() {
        TrainerFeedbackRequest closed = request(REQUEST_ID, COURSE_ID, TRAINER_ID, FeedbackRequestStatus.CLOSED, NOW_ODT.minusDays(20));
        when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(closed));
        when(enrollments.isEnrolled(LEARNER_ID, COURSE_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.submit(LEARNER, REQUEST_ID, GOOD)).isInstanceOf(FeedbackRequestClosedException.class);
        verify(submissions, never()).saveAndFlush(any());
    }

    @Test
    void answeringTwiceIsAConflictEvenInARace() {
        when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(openRequest()));
        when(enrollments.isEnrolled(LEARNER_ID, COURSE_ID)).thenReturn(true);
        when(submissions.existsByRequestIdAndLearnerId(REQUEST_ID, LEARNER_ID)).thenReturn(true, false);
        when(submissions.saveAndFlush(any(TrainerFeedbackSubmission.class))).thenThrow(new DataIntegrityViolationException("uq"));

        assertThatThrownBy(() -> service.submit(LEARNER, REQUEST_ID, GOOD))
                .isInstanceOf(DuplicateFeedbackException.class)
                .extracting("status", "code").containsExactly(HttpStatus.CONFLICT, "DUPLICATE_FEEDBACK");
        assertThatThrownBy(() -> service.submit(LEARNER, REQUEST_ID, GOOD)).isInstanceOf(DuplicateFeedbackException.class);
    }

    @Test
    void missingRequestIsNotFound() {
        when(requests.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.submit(LEARNER, 999L, GOOD)).isInstanceOf(FeedbackRequestNotFoundException.class);
        verifyNoInteractions(enrollments);
    }

    @Test
    void ratingsMustBeOneToFiveAndOverallIsRequired() {
        when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(openRequest()));
        when(enrollments.isEnrolled(LEARNER_ID, COURSE_ID)).thenReturn(true);

        for (FeedbackSubmissionRequest bad : List.of(
                new FeedbackSubmissionRequest(null, 3, 3, 3, 3, null),
                new FeedbackSubmissionRequest(0, null, null, null, null, null),
                new FeedbackSubmissionRequest(5, 6, null, null, null, null),
                new FeedbackSubmissionRequest(5, null, 0, null, null, null),
                new FeedbackSubmissionRequest(5, null, null, 9, null, null),
                new FeedbackSubmissionRequest(5, null, null, null, -1, null),
                new FeedbackSubmissionRequest(5, null, null, null, null, "x".repeat(1001)))) {
            ReviewException e = catchThrowableOfType(ReviewException.class, () -> service.submit(LEARNER, REQUEST_ID, bad));
            assertThat(e.getStatus()).as(bad.toString()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(e.getCode()).isIn("INVALID_RATING", "COMMENT_TOO_LONG");
        }
        verify(submissions, never()).saveAndFlush(any());
    }
}
