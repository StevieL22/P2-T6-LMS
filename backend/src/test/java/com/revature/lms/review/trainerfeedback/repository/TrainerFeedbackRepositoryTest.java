package com.revature.lms.review.trainerfeedback.repository;

import com.revature.lms.review.ReviewH2;
import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackRequest;
import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackSubmission;
import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackRequestStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The two trainer feedback tables through their JPA repositories (H2, tables built from the entities). */
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DataJpaTest(properties = {
        ReviewH2.DRIVER, ReviewH2.USER, ReviewH2.PASSWORD, ReviewH2.DDL, ReviewH2.SCHEMA,
        ReviewH2.FLYWAY_OFF, ReviewH2.SQL_INIT_OFF,
        "spring.datasource.url=jdbc:h2:mem:tf-repo;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS monolith"
})
class TrainerFeedbackRepositoryTest {

    @Autowired
    private TrainerFeedbackRequestRepository requests;
    @Autowired
    private TrainerFeedbackSubmissionRepository submissions;

    @BeforeEach
    void clean() {
        submissions.deleteAll();
        requests.deleteAll();
    }

    private TrainerFeedbackRequest request(long courseId, long trainerId, FeedbackRequestStatus status, String createdAt) {
        return requests.saveAndFlush(TrainerFeedbackRequest.builder()
                .courseId(courseId).trainerId(trainerId).status(status).message("How am I doing?")
                .createdAt(OffsetDateTime.parse(createdAt)).build());
    }

    private TrainerFeedbackSubmission answer(long requestId, long learnerId, int overall) {
        return submissions.saveAndFlush(TrainerFeedbackSubmission.builder()
                .requestId(requestId).learnerId(learnerId).overallRating(overall).clarityRating(4).comment("Good pace").build());
    }

    @Test
    void savingARequestGeneratesIdTimestampsAndOpensItNow() {
        TrainerFeedbackRequest saved = requests.saveAndFlush(TrainerFeedbackRequest.builder().courseId(1L).trainerId(5L).build());

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getStatus()).isEqualTo(FeedbackRequestStatus.OPEN);
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getOpensAt()).isEqualTo(saved.getCreatedAt());
        assertThat(saved.getClosedAt()).isNull();
    }

    @Test
    void findsTheOpenRequestsOfACourseAndOfSeveralCourses() {
        TrainerFeedbackRequest open = request(1L, 5L, FeedbackRequestStatus.OPEN, "2026-12-01T10:00:00Z");
        request(1L, 5L, FeedbackRequestStatus.CLOSED, "2026-11-01T10:00:00Z");
        TrainerFeedbackRequest other = request(3L, 6L, FeedbackRequestStatus.OPEN, "2026-12-02T10:00:00Z");

        assertThat(requests.findByCourseIdAndStatus(1L, FeedbackRequestStatus.OPEN))
                .extracting(TrainerFeedbackRequest::getId).containsExactly(open.getId());
        assertThat(requests.findByCourseIdInAndStatus(List.of(1L, 3L), FeedbackRequestStatus.OPEN))
                .extracting(TrainerFeedbackRequest::getId).containsExactlyInAnyOrder(open.getId(), other.getId());
    }

    @Test
    void listsATrainersRequestsAndAllRequestsNewestFirst() {
        TrainerFeedbackRequest older = request(1L, 5L, FeedbackRequestStatus.CLOSED, "2026-11-01T10:00:00Z");
        TrainerFeedbackRequest newer = request(2L, 5L, FeedbackRequestStatus.OPEN, "2026-12-01T10:00:00Z");
        TrainerFeedbackRequest someoneElse = request(3L, 6L, FeedbackRequestStatus.OPEN, "2026-11-15T10:00:00Z");

        assertThat(requests.findByTrainerIdOrderByCreatedAtDescIdDesc(5L))
                .extracting(TrainerFeedbackRequest::getId).containsExactly(newer.getId(), older.getId());
        assertThat(requests.findAllByOrderByCreatedAtDescIdDesc())
                .extracting(TrainerFeedbackRequest::getId).containsExactly(newer.getId(), someoneElse.getId(), older.getId());
    }

    @Test
    void savingAnAnswerGeneratesIdAndTimestamp() {
        long requestId = request(1L, 5L, FeedbackRequestStatus.OPEN, "2026-12-01T10:00:00Z").getId();

        TrainerFeedbackSubmission saved = answer(requestId, 7L, 5);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getPaceRating()).isNull();
    }

    @Test
    void aLearnerAnswersARequestOnlyOnce() {
        long requestId = request(1L, 5L, FeedbackRequestStatus.OPEN, "2026-12-01T10:00:00Z").getId();
        answer(requestId, 7L, 5);

        assertThat(submissions.existsByRequestIdAndLearnerId(requestId, 7L)).isTrue();
        assertThat(submissions.existsByRequestIdAndLearnerId(requestId, 8L)).isFalse();
        assertThatThrownBy(() -> answer(requestId, 7L, 3)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findsAnswersOfSeveralRequestsAndWhichOnesALearnerAnswered() {
        long first = request(1L, 5L, FeedbackRequestStatus.OPEN, "2026-12-01T10:00:00Z").getId();
        long second = request(3L, 6L, FeedbackRequestStatus.OPEN, "2026-12-02T10:00:00Z").getId();
        long third = request(2L, 5L, FeedbackRequestStatus.OPEN, "2026-12-03T10:00:00Z").getId();
        answer(first, 7L, 5);
        answer(first, 8L, 4);
        answer(second, 7L, 2);

        assertThat(submissions.findByRequestIdInOrderByCreatedAtAscIdAsc(List.of(first, second)))
                .extracting(TrainerFeedbackSubmission::getOverallRating).containsExactly(5, 4, 2);
        assertThat(submissions.findAnsweredRequestIds(7L, List.of(first, second, third)))
                .containsExactlyInAnyOrder(first, second);
        assertThat(submissions.findAnsweredRequestIds(9L, List.of(first, second, third))).isEmpty();
    }
}
