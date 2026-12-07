package com.revature.lms.review.trainerfeedback.domain;

import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackRequest;
import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackRequestStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** A request is open while its status is OPEN and its optional close date has not passed. */
class TrainerFeedbackRequestTest {

    private static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");

    private static TrainerFeedbackRequest request(FeedbackRequestStatus status, String closesAt) {
        return TrainerFeedbackRequest.builder().id(1L).courseId(1L).trainerId(5L).status(status)
                .closesAt(closesAt == null ? null : OffsetDateTime.parse(closesAt)).build();
    }

    @Test
    void openWithoutCloseDateStaysOpen() {
        TrainerFeedbackRequest r = request(FeedbackRequestStatus.OPEN, null);

        assertThat(r.isOpenAt(NOW)).isTrue();
        assertThat(r.effectiveStatus(NOW)).isEqualTo(FeedbackRequestStatus.OPEN);
        assertThat(r.effectiveClosedAt(NOW)).isNull();
    }

    @Test
    void openUntilTheCloseDateThenClosed() {
        assertThat(request(FeedbackRequestStatus.OPEN, "2026-12-05T00:00:00Z").isOpenAt(NOW)).isTrue();

        TrainerFeedbackRequest expired = request(FeedbackRequestStatus.OPEN, "2026-12-04T12:00:00Z");
        assertThat(expired.isOpenAt(NOW)).isFalse();
        assertThat(expired.effectiveStatus(NOW)).isEqualTo(FeedbackRequestStatus.CLOSED);
        assertThat(expired.effectiveClosedAt(NOW)).isEqualTo(OffsetDateTime.parse("2026-12-04T12:00:00Z"));
    }

    @Test
    void closingSetsStatusAndKeepsTheFirstCloseTime() {
        TrainerFeedbackRequest r = request(FeedbackRequestStatus.OPEN, null);
        OffsetDateTime first = OffsetDateTime.parse("2026-12-04T12:00:00Z");

        r.close(first);
        r.close(first.plusDays(1));

        assertThat(r.getStatus()).isEqualTo(FeedbackRequestStatus.CLOSED);
        assertThat(r.isOpenAt(NOW)).isFalse();
        assertThat(r.effectiveClosedAt(NOW)).isEqualTo(first);
    }
}
