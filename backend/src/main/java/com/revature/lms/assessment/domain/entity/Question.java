package com.revature.lms.assessment.domain.entity;

import com.revature.lms.assessment.domain.enums.CodeLanguage;
import com.revature.lms.assessment.domain.enums.QuestionType;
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
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/** One question of a quiz (table monolith.question). */
@Entity
@Table(name = "question",
        uniqueConstraints = @UniqueConstraint(name = "question_assessment_position_unique",
                columnNames = {"assessment_id", "\"position\""}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class Question extends TimestampedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "question_id")
    private Long id;

    /** LAZY = the quiz is only loaded from the database if someone actually asks for it. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id", nullable = false)
    private Assessment assessment;

    @Column(name = "prompt", nullable = false)
    private String prompt;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type", nullable = false, length = 20)
    @Builder.Default
    private QuestionType questionType = QuestionType.SINGLE_CHOICE;

    @Column(name = "points", nullable = false)
    private Long points;

    /** Order inside the quiz, starting at 1. Quoted because "position" is an SQL keyword. */
    @Column(name = "\"position\"", nullable = false)
    private Long position;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    @Builder.Default
    private List<QuestionOption> options = new ArrayList<>();

    /** CODING only (V5_3): the language the learner answers in. null for choice questions. */
    @Enumerated(EnumType.STRING)
    @Column(name = "language", length = 20)
    private CodeLanguage language;

    /** CODING only: code the learner's editor starts with. */
    @Column(name = "starter_code", length = 20_000)
    private String starterCode;

    /** CODING only: the tests the answer is run against (samples first is NOT required - order is the trainer's). */
    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    @Builder.Default
    private List<QuestionTestCase> testCases = new ArrayList<>();

    /** Adds an answer choice at the end, links it back to this question, and numbers it. */
    public void addOption(QuestionOption option) {
        option.setQuestion(this);
        option.setPosition((long) options.size() + 1);
        options.add(option);
    }

    /** Adds a test case at the end, links it back to this question, and numbers it. */
    public void addTestCase(QuestionTestCase testCase) {
        testCase.setQuestion(this);
        testCase.setPosition((long) testCases.size() + 1);
        testCases.add(testCase);
    }

    public boolean isCoding() {
        return questionType == QuestionType.CODING;
    }
}
