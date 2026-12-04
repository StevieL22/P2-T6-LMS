package com.revature.lms.assessment.domain.entity;

import com.revature.lms.assessment.domain.enums.AttemptStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * One graded submission of a quiz by a learner (table monolith.attempt). Never deleted.
 * score is the percentage (0-100); earnedPoints/totalPoints keep the exact numbers.
 */
@Entity
@Table(name = "attempt",
        uniqueConstraints = @UniqueConstraint(name = "attempt_number_unique",
                columnNames = {"assessment_id", "user_id", "attempt_number"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class Attempt extends TimestampedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "attempt_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id", nullable = false)
    private Assessment assessment;

    /** The learner. A plain id: users belong to another module. */
    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** 1 for the first try, 2 for the second... unique per learner and quiz. */
    @Column(name = "attempt_number", nullable = false)
    private Long attemptNumber;

    @Column(name = "score")
    private Long score;

    @Column(name = "earned_points", nullable = false)
    private Long earnedPoints;

    @Column(name = "total_points", nullable = false)
    private Long totalPoints;

    @Column(name = "passed", nullable = false)
    private boolean passed;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    private AttemptStatus status = AttemptStatus.SUBMITTED;

    @Column(name = "submitted_at")
    private OffsetDateTime submittedAt;

    @OneToMany(mappedBy = "attempt", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<AttemptAnswer> answers = new ArrayList<>();

    /** Adds one answer and links it back to this attempt. */
    public void addAnswer(AttemptAnswer answer) {
        answer.setAttempt(this);
        answers.add(answer);
    }
}
