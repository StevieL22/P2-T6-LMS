package com.revature.lms.assessment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Entity
@Table(name = "attempt", schema = "monolith")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Attempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "attempt_id")
    private Long id;

    @Column(name = "assessment_id", nullable = false)
    private Long assessmentId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "enrollment_id")
    private Long enrolmentId;

    @Column(name = "attempt_number", nullable = false)
    private Integer attemptNumber;

    @Column(name = "score", nullable = false)
    private Long score;

    @Column(name = "max_score", nullable = false)
    private Long maxScore;

    @Column(name = "score_percent", nullable = false)
    private BigDecimal scorePercent;

    @Column(name = "passed", nullable = false)
    private boolean passed;

    @Column(name = "status", columnDefinition = "varchar")
    private String status;

    @Column(name = "submitted_at")
    private OffsetDateTime submittedAt;

    public Attempt(Long assessmentId, Long userId, Long enrolmentId, int attemptNumber, long score,
                   long maxScore, BigDecimal scorePercent, boolean passed) {
        this.assessmentId = assessmentId;
        this.userId = userId;
        this.enrolmentId = enrolmentId;
        this.attemptNumber = attemptNumber;
        this.score = score;
        this.maxScore = maxScore;
        this.scorePercent = scorePercent;
        this.passed = passed;
        this.status = "SUBMITTED";
    }

    @PrePersist
    void prePersist() {
        if (submittedAt == null) {
            submittedAt = OffsetDateTime.now(ZoneOffset.UTC);
        }
    }
}
