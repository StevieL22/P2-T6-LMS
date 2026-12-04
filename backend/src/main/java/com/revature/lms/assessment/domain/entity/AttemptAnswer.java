package com.revature.lms.assessment.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * The learner's answer to one question in one attempt (table monolith.attempt_answer):
 * the option they picked (choice questions) OR the code they wrote (CODING questions, V5_3) - never both.
 * The grading result (correct, pointsAwarded) is saved with it, so old results never need
 * to be re-calculated. Question and option are plain ids; the database's composite foreign key
 * (question_id, selected_option_id) guarantees the option really belongs to that question.
 */
@Entity
@Table(name = "attempt_answer",
        uniqueConstraints = @UniqueConstraint(name = "attempt_answer_attempt_question_unique",
                columnNames = {"attempt_id", "question_id"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class AttemptAnswer extends TimestampedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "answer_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attempt_id", nullable = false)
    private Attempt attempt;

    @Column(name = "question_id", nullable = false)
    private Long questionId;

    /** Choice questions only; null for a CODING answer. */
    @Column(name = "selected_option_id")
    private Long selectedOptionId;

    /** CODING questions only: the learner's program, kept so the result can show it again. */
    @Column(name = "code_answer", length = 20_000)
    private String codeAnswer;

    /** CODING only: how many of ALL the test cases (hidden ones included) the program passed. */
    @Column(name = "tests_passed")
    private Long testsPassed;

    @Column(name = "tests_total")
    private Long testsTotal;

    @Column(name = "is_correct", nullable = false)
    private boolean correct;

    @Column(name = "points_awarded", nullable = false)
    private Long pointsAwarded;
}
