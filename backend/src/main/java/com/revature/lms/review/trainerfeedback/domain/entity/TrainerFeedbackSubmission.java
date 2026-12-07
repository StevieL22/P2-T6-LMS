package com.revature.lms.review.trainerfeedback.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * One learner's answer to a feedback request (table monolith.trainer_feedback_response, V5_2).
 * Called "Submission" in Java so it is never confused with the *Response DTO classes.
 * Overall rating is required; the four category ratings are optional (1-5). One answer per learner per request.
 * The learner id is stored for admins (abuse cases) and for the "answer once" rule - it is never sent to trainers.
 */
@Entity
@Table(name = "trainer_feedback_response", schema = "monolith",
        uniqueConstraints = @UniqueConstraint(name = "uq_tf_response_request_learner", columnNames = {"request_id", "learner_id"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrainerFeedbackSubmission {

    public static final int MAX_COMMENT_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "response_id")
    private Long id;

    @Column(name = "request_id", nullable = false, updatable = false)
    private Long requestId;

    @Column(name = "learner_id", nullable = false, updatable = false)
    private Long learnerId;

    @Column(name = "overall_rating", nullable = false)
    private Integer overallRating;

    @Column(name = "clarity_rating")
    private Integer clarityRating;

    @Column(name = "pace_rating")
    private Integer paceRating;

    @Column(name = "helpfulness_rating")
    private Integer helpfulnessRating;

    @Column(name = "engagement_rating")
    private Integer engagementRating;

    @Column(name = "comment", length = MAX_COMMENT_LENGTH)
    private String comment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now(ZoneOffset.UTC);
        }
    }
}
