package com.revature.lms.review.trainerfeedback;

import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackRequest;
import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackSubmission;
import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackRequestStatus;

import java.time.OffsetDateTime;

import static com.revature.lms.review.ReviewFixtures.COURSE_ID;
import static com.revature.lms.review.ReviewFixtures.NOW;
import static com.revature.lms.review.ReviewFixtures.TRAINER_ID;

/** Test data for trainer feedback (same users/courses as ReviewFixtures: trainer 5 owns course 1). */
public final class TrainerFeedbackFixtures {

    public static final long REQUEST_ID = 300L;
    public static final OffsetDateTime NOW_ODT = OffsetDateTime.ofInstant(NOW, java.time.ZoneOffset.UTC);

    public static TrainerFeedbackRequest openRequest() {
        return request(REQUEST_ID, COURSE_ID, TRAINER_ID, FeedbackRequestStatus.OPEN, NOW_ODT.minusDays(2));
    }

    public static TrainerFeedbackRequest request(long id, long courseId, long trainerId, FeedbackRequestStatus status,
                                                 OffsetDateTime createdAt) {
        return TrainerFeedbackRequest.builder()
                .id(id).courseId(courseId).trainerId(trainerId).status(status).message("How is my teaching?")
                .opensAt(createdAt).createdAt(createdAt).updatedAt(createdAt)
                .closedAt(status == FeedbackRequestStatus.CLOSED ? createdAt.plusDays(7) : null)
                .build();
    }

    /** overall, clarity, pace, helpfulness, engagement (null = not answered) */
    public static TrainerFeedbackSubmission answer(long id, long requestId, long learnerId, Integer overall, Integer clarity,
                                                   Integer pace, Integer helpfulness, Integer engagement, String comment) {
        return TrainerFeedbackSubmission.builder()
                .id(id).requestId(requestId).learnerId(learnerId)
                .overallRating(overall).clarityRating(clarity).paceRating(pace)
                .helpfulnessRating(helpfulness).engagementRating(engagement)
                .comment(comment).createdAt(NOW_ODT.minusHours(id)).build();
    }

    public static TrainerFeedbackSubmission answer(long id, long requestId, long learnerId, int overall) {
        return answer(id, requestId, learnerId, overall, overall, overall, overall, overall, null);
    }

    private TrainerFeedbackFixtures() {
    }
}
