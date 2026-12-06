package com.revature.lms.review.trainerfeedback.domain.entity;

import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackRequestStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * A trainer's request for anonymous feedback on their teaching in one course (table
 * monolith.trainer_feedback_request, V5_2). Linked to the course and trainer by id only.
 * It is open while status = OPEN and the optional close date has not passed.
 */
@Entity
@Table(name = "trainer_feedback_request", schema = "monolith")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrainerFeedbackRequest {

    public static final int MAX_MESSAGE_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "request_id")
    private Long id;

    @Column(name = "course_id", nullable = false, updatable = false)
    private Long courseId;

    @Column(name = "trainer_id", nullable = false, updatable = false)
    private Long trainerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    @Builder.Default
    private FeedbackRequestStatus status = FeedbackRequestStatus.OPEN;

    @Column(name = "message", length = MAX_MESSAGE_LENGTH)
    private String message;

    @Column(name = "opens_at", nullable = false)
    private OffsetDateTime opensAt;

    @Column(name = "closes_at")
    private OffsetDateTime closesAt;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    void onCreate() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        if (createdAt == null) {
            createdAt = now;
        }
        if (opensAt == null) {
            opensAt = createdAt;
        }
        if (status == null) {
            status = FeedbackRequestStatus.OPEN;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    /** OPEN and the close date (if any) is still in the future. */
    public boolean isOpenAt(Instant now) {
        return status == FeedbackRequestStatus.OPEN && (closesAt == null || closesAt.toInstant().isAfter(now));
    }

    /** What users see: an OPEN request whose close date passed is shown as CLOSED. */
    public FeedbackRequestStatus effectiveStatus(Instant now) {
        return isOpenAt(now) ? FeedbackRequestStatus.OPEN : FeedbackRequestStatus.CLOSED;
    }

    /** When it closed: the time it was closed, or its close date if that passed first. */
    public OffsetDateTime effectiveClosedAt(Instant now) {
        if (closedAt != null) {
            return closedAt;
        }
        return isOpenAt(now) ? null : closesAt;
    }

    /** Close the request; closing twice keeps the first close time. */
    public void close(OffsetDateTime when) {
        status = FeedbackRequestStatus.CLOSED;
        if (closedAt == null) {
            closedAt = when;
        }
    }
}
