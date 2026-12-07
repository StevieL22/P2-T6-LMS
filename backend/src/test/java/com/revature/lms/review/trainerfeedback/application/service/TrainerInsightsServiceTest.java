package com.revature.lms.review.trainerfeedback.application.service;

import com.revature.lms.review.application.service.CourseGateway;
import com.revature.lms.review.application.service.CourseGateway.CourseInfo;
import com.revature.lms.review.exception.ReviewException;
import com.revature.lms.review.trainerfeedback.application.dto.AdminFeedbackAnswerResponse;
import com.revature.lms.review.trainerfeedback.application.dto.AdminFeedbackRequestResponse;
import com.revature.lms.review.trainerfeedback.application.dto.TrainerInsightDetailResponse;
import com.revature.lms.review.trainerfeedback.application.dto.TrainerInsightResponse;
import com.revature.lms.review.trainerfeedback.application.service.FeedbackPeopleDirectory.Person;
import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackRequest;
import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackRequestStatus;
import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackTrend;
import com.revature.lms.review.trainerfeedback.repository.TrainerFeedbackRequestRepository;
import com.revature.lms.review.trainerfeedback.repository.TrainerFeedbackSubmissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.revature.lms.review.ReviewFixtures.*;
import static com.revature.lms.review.trainerfeedback.TrainerFeedbackFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * FR-M5-26/27: admins read every trainer's feedback (read-only) - averages, trend, "Needs attention" when the
 * overall average is below 3.0 with 3+ answers - and, in the detail, who wrote each answer.
 * Data: Tara (5) owns courses 1+2, Omar (6) owns 3, Nina (11) owns 4 and never asked.
 */
@ExtendWith(MockitoExtension.class)
class TrainerInsightsServiceTest {

    private static final long NINA_ID = 11L;

    @Mock
    private TrainerFeedbackRequestRepository requests;
    @Mock
    private TrainerFeedbackSubmissionRepository submissions;
    @Mock
    private CourseGateway courses;
    @Mock
    private FeedbackPeopleDirectory people;

    private TrainerInsightsService service;

    private final TrainerFeedbackRequest taraOld = request(400L, COURSE_ID, TRAINER_ID, FeedbackRequestStatus.CLOSED, NOW_ODT.minusDays(40));
    private final TrainerFeedbackRequest omar = request(402L, 3L, OTHER_TRAINER_ID, FeedbackRequestStatus.CLOSED, NOW_ODT.minusDays(10));
    private final TrainerFeedbackRequest taraNew = request(401L, COURSE_ID, TRAINER_ID, FeedbackRequestStatus.OPEN, NOW_ODT.minusDays(5));

    @BeforeEach
    void setUp() {
        service = new TrainerInsightsService(requests, submissions, courses, people, CLOCK);
        lenient().when(courses.findAllActive()).thenReturn(List.of(
                COURSE, new CourseInfo(4L, NINA_ID, "Intro to SQL", true),
                new CourseInfo(3L, OTHER_TRAINER_ID, "React Basics", true), new CourseInfo(2L, TRAINER_ID, "Spring Boot APIs", true)));
        lenient().when(requests.findAllByOrderByCreatedAtDescIdDesc()).thenReturn(List.of(taraNew, omar, taraOld));
        lenient().when(submissions.findByRequestIdInOrderByCreatedAtAscIdAsc(anyCollection())).thenAnswer(inv -> {
            var ids = inv.<java.util.Collection<Long>>getArgument(0);
            return java.util.stream.Stream.of(
                    answer(1, 400L, LEARNER_ID, 4), answer(2, 400L, OTHER_LEARNER_ID, 4), answer(3, 400L, 9L, 5),
                    answer(4, 402L, LEARNER_ID, 3, 2, 2, 3, 3, "Hard to follow"), answer(5, 402L, OTHER_LEARNER_ID, 2),
                    answer(6, 402L, 9L, 3),
                    answer(7, 401L, LEARNER_ID, 5), answer(8, 401L, OTHER_LEARNER_ID, 4), answer(9, 401L, 9L, 4),
                    answer(10, 401L, 10L, 5, 5, 5, 5, 5, "Loved the labs"))
                    .filter(a -> ids.contains(a.getRequestId())).toList();
        });
        lenient().when(people.find(any())).thenReturn(Map.of(
                TRAINER_ID, new Person(TRAINER_ID, "Tara Trainer", "tara@lms.test"),
                OTHER_TRAINER_ID, new Person(OTHER_TRAINER_ID, "Omar Owens", "omar@lms.test"),
                NINA_ID, new Person(NINA_ID, "Nina Newman", "nina@lms.test"),
                LEARNER_ID, new Person(LEARNER_ID, "Leo Learner", "leo@lms.test"),
                OTHER_LEARNER_ID, new Person(OTHER_LEARNER_ID, "Olga Other", "olga@lms.test")));
        lenient().when(courses.findNames(anyCollection())).thenReturn(Map.of(COURSE_ID, "Java Fundamentals", 3L, "React Basics"));
    }

    @Test
    void everyTrainerGetsARowFlaggedOnesFirst() {
        List<TrainerInsightResponse> rows = service.getInsights(ADMIN, null, null, null, false);

        assertThat(rows).extracting(TrainerInsightResponse::trainerName).containsExactly("Omar Owens", "Nina Newman", "Tara Trainer");

        TrainerInsightResponse omarRow = rows.get(0);
        assertThat(omarRow.responseCount()).isEqualTo(3);
        assertThat(omarRow.averages().overall()).isEqualTo(2.7);
        assertThat(omarRow.averages().clarity()).isEqualTo(2.3);
        assertThat(omarRow.needsAttention()).isTrue();
        assertThat(omarRow.trend()).isEqualTo(FeedbackTrend.NONE);
        assertThat(omarRow.trendDelta()).isNull();

        TrainerInsightResponse nina = rows.get(1);
        assertThat(nina.courseCount()).isEqualTo(1);
        assertThat(nina.requestCount()).isZero();
        assertThat(nina.responseCount()).isZero();
        assertThat(nina.averages().overall()).isNull();
        assertThat(nina.lastRequestAt()).isNull();
        assertThat(nina.needsAttention()).isFalse();

        TrainerInsightResponse tara = rows.get(2);
        assertThat(tara.courseCount()).isEqualTo(2);
        assertThat(tara.requestCount()).isEqualTo(2);
        assertThat(tara.responseCount()).isEqualTo(7);
        assertThat(tara.averages().overall()).isEqualTo(4.4);          // 31 / 7
        assertThat(tara.lastRequestAt()).isEqualTo(NOW_ODT.minusDays(5));
        assertThat(tara.trend()).isEqualTo(FeedbackTrend.UP);           // 4.5 now vs 4.33 before
        assertThat(tara.trendDelta()).isEqualTo(0.2);
        assertThat(tara.needsAttention()).isFalse();
    }

    @Test
    void flaggedOnlyKeepsTheTrainersThatNeedAttention() {
        assertThat(service.getInsights(ADMIN, null, null, null, true))
                .extracting(TrainerInsightResponse::trainerId).containsExactly(OTHER_TRAINER_ID);
    }

    @Test
    void aCourseFilterKeepsThatCoursesTrainerAndRequests() {
        List<TrainerInsightResponse> rows = service.getInsights(ADMIN, COURSE_ID, null, null, false);

        assertThat(rows).extracting(TrainerInsightResponse::trainerId).containsExactly(TRAINER_ID);
        assertThat(rows.get(0).responseCount()).isEqualTo(7);
    }

    @Test
    void aDateRangeKeepsRequestsCreatedInsideIt() {
        LocalDate from = NOW_ODT.minusDays(7).toLocalDate();
        LocalDate to = NOW_ODT.toLocalDate();

        List<TrainerInsightResponse> rows = service.getInsights(ADMIN, null, from, to, false);

        TrainerInsightResponse tara = rows.stream().filter(r -> r.trainerId() == TRAINER_ID).findFirst().orElseThrow();
        assertThat(tara.requestCount()).isEqualTo(1);
        assertThat(tara.averages().overall()).isEqualTo(4.5);
        assertThat(tara.trend()).isEqualTo(FeedbackTrend.NONE);
        TrainerInsightResponse omarRow = rows.stream().filter(r -> r.trainerId() == OTHER_TRAINER_ID).findFirst().orElseThrow();
        assertThat(omarRow.responseCount()).isZero();
        assertThat(omarRow.needsAttention()).isFalse();

        assertThat(service.getInsights(ADMIN, null, NOW_ODT.minusDays(41).toLocalDate(), NOW_ODT.minusDays(40).toLocalDate(), false)
                .stream().filter(r -> r.trainerId() == TRAINER_ID).findFirst().orElseThrow().requestCount()).isEqualTo(1);
    }

    @Test
    void trendGoesDownOrStaysTheSame() {
        when(requests.findAllByOrderByCreatedAtDescIdDesc()).thenReturn(List.of(taraNew, taraOld));
        when(submissions.findByRequestIdInOrderByCreatedAtAscIdAsc(anyCollection())).thenReturn(List.of(
                answer(1, 400L, LEARNER_ID, 5), answer(2, 401L, LEARNER_ID, 3)));
        assertThat(row(TRAINER_ID).trend()).isEqualTo(FeedbackTrend.DOWN);
        assertThat(row(TRAINER_ID).trendDelta()).isEqualTo(-2.0);

        when(submissions.findByRequestIdInOrderByCreatedAtAscIdAsc(anyCollection())).thenReturn(List.of(
                answer(1, 400L, LEARNER_ID, 4), answer(2, 401L, LEARNER_ID, 4)));
        assertThat(row(TRAINER_ID).trend()).isEqualTo(FeedbackTrend.SAME);
        assertThat(row(TRAINER_ID).trendDelta()).isEqualTo(0.0);
    }

    @Test
    void noRequestsAtAllStillListsTheTrainers() {
        when(requests.findAllByOrderByCreatedAtDescIdDesc()).thenReturn(List.of());

        assertThat(service.getInsights(ADMIN, null, null, null, false)).hasSize(3)
                .allSatisfy(r -> assertThat(r.responseCount()).isZero());
    }

    @Test
    void aTrainerUnknownToM1IsShownWithAPlaceholderName() {
        when(people.find(any())).thenReturn(Map.of());

        assertThat(service.getInsights(ADMIN, null, null, null, false))
                .extracting(TrainerInsightResponse::trainerName).contains("Trainer #" + TRAINER_ID);
    }

    @Test
    void detailShowsEveryRequestAndWhoWroteEachAnswer() {
        TrainerInsightDetailResponse detail = service.getTrainerDetail(ADMIN, TRAINER_ID, null, null, null);

        assertThat(detail.trainer().trainerName()).isEqualTo("Tara Trainer");
        assertThat(detail.requests()).extracting(AdminFeedbackRequestResponse::requestId).containsExactly(401L, 400L);
        AdminFeedbackRequestResponse latest = detail.requests().get(0);
        assertThat(latest.courseName()).isEqualTo("Java Fundamentals");
        assertThat(latest.status()).isEqualTo(FeedbackRequestStatus.OPEN);
        assertThat(latest.responseCount()).isEqualTo(4);
        assertThat(latest.averages().overall()).isEqualTo(4.5);
        assertThat(latest.responses()).extracting(AdminFeedbackAnswerResponse::learnerName)
                .containsExactly("Leo Learner", "Olga Other", "Learner #9", "Learner #10");
        AdminFeedbackAnswerResponse loved = latest.responses().get(3);
        assertThat(loved.comment()).isEqualTo("Loved the labs");
        assertThat(loved.learnerId()).isEqualTo(10L);
        assertThat(latest.responses().get(0).learnerEmail()).isEqualTo("leo@lms.test");
    }

    @Test
    void detailFiltersByCourseAndDate() {
        TrainerInsightDetailResponse detail = service.getTrainerDetail(ADMIN, TRAINER_ID, 2L, null, null);
        assertThat(detail.requests()).isEmpty();
        assertThat(detail.trainer().responseCount()).isZero();

        detail = service.getTrainerDetail(ADMIN, TRAINER_ID, null, NOW_ODT.minusDays(45).toLocalDate(), NOW_ODT.minusDays(30).toLocalDate());
        assertThat(detail.requests()).extracting(AdminFeedbackRequestResponse::requestId).containsExactly(400L);
    }

    @Test
    void unknownTrainerIsNotFound() {
        ReviewException e = catchThrowableOfType(ReviewException.class, () -> service.getTrainerDetail(ADMIN, 99L, null, null, null));

        assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(e.getCode()).isEqualTo("TRAINER_NOT_FOUND");
    }

    @Test
    void fromAfterToIsABadRequest() {
        LocalDate day = NOW_ODT.toLocalDate();

        ReviewException e = catchThrowableOfType(ReviewException.class,
                () -> service.getInsights(ADMIN, null, day, day.minusDays(1), false));
        assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(e.getCode()).isEqualTo("INVALID_DATE_RANGE");
        assertThat(catchThrowableOfType(ReviewException.class,
                () -> service.getTrainerDetail(ADMIN, TRAINER_ID, null, day, day.minusDays(1))).getCode()).isEqualTo("INVALID_DATE_RANGE");
    }

    @Test
    void onlyAdminsSeeInsights() {
        for (var actor : List.of(TRAINER, LEARNER)) {
            ReviewException e = catchThrowableOfType(ReviewException.class, () -> service.getInsights(actor, null, null, null, false));
            assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(e.getCode()).isEqualTo("ROLE_NOT_ALLOWED");
            assertThat(catchThrowableOfType(ReviewException.class,
                    () -> service.getTrainerDetail(actor, TRAINER_ID, null, null, null)).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        }
        verifyNoInteractions(requests, submissions, people);
    }

    private TrainerInsightResponse row(long trainerId) {
        return service.getInsights(ADMIN, null, null, null, false).stream()
                .filter(r -> r.trainerId() == trainerId).findFirst().orElseThrow();
    }
}
