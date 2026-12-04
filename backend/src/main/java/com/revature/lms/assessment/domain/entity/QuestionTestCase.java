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
 * One test of a CODING question (table monolith.question_test_case, added by V5_3): the program gets
 * {@code input} on stdin and must print {@code expectedOutput}. A SAMPLE test is shown to learners;
 * a hidden one never leaves the server (like a correct option), so learners can't hard-code the answers.
 */
@Entity
@Table(name = "question_test_case",
        uniqueConstraints = @UniqueConstraint(name = "question_test_case_position_unique",
                columnNames = {"question_id", "\"position\""}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class QuestionTestCase extends TimestampedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "test_case_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "input", nullable = false, length = 10_000)
    private String input;

    @Column(name = "expected_output", nullable = false, length = 10_000)
    private String expectedOutput;

    /** true = learners see it (and can run it before submitting); false = hidden, only used for grading. */
    @Column(name = "is_sample", nullable = false)
    private boolean sample;

    /** Order inside the question, starting at 1. */
    @Column(name = "\"position\"", nullable = false)
    private Long position;
}
