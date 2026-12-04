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
 * One answer choice of a question (table monolith.question_option).
 * The "correct" flag must never be sent to a learner before they submit.
 */
@Entity
@Table(name = "question_option",
        uniqueConstraints = @UniqueConstraint(name = "question_option_question_position_unique",
                columnNames = {"question_id", "\"position\""}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class QuestionOption extends TimestampedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "option_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "option_text", nullable = false)
    private String optionText;

    @Column(name = "is_correct", nullable = false)
    private boolean correct;

    @Column(name = "\"position\"", nullable = false)
    private Long position;
}
