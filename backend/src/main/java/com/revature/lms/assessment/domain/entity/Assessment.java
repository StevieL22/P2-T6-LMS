package com.revature.lms.assessment.domain.entity;

import com.revature.lms.assessment.domain.enums.AssessmentStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A quiz that belongs to a course (table monolith.assessment).
 *
 * It is the "aggregate root": questions and options are saved, updated and deleted through it
 * (cascade), so a quiz is always stored as one consistent unit.
 * The course and users are stored as plain ids, so this module does not depend on other
 * modules' entity classes.
 */
@Entity
@Table(name = "assessment")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class Assessment extends TimestampedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "assessment_id")
    private Long id;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", length = 2000)
    private String description;

    /** Percentage (0-100) a learner needs to pass. */
    @Column(name = "passing_score", nullable = false)
    private Long passingScore;

    @Column(name = "max_attempts", nullable = false)
    private Long maxAttempts;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private AssessmentStatus status = AssessmentStatus.DRAFT;

    /** Soft delete: false means "deleted" - the row and its attempts are kept. */
    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "published_at")
    private OffsetDateTime publishedAt;

    /** Optional: minutes from starting an attempt to submitting it. null = no limit. */
    @Column(name = "time_limit_minutes")
    private Long timeLimitMinutes;

    /** Optional: after this moment no new attempts. null = no due date. */
    @Column(name = "due_at")
    private OffsetDateTime dueAt;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_by")
    private Long updatedBy;

    @OneToMany(mappedBy = "assessment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    @Builder.Default
    private List<Question> questions = new ArrayList<>();

    /** Adds a question at the end, links it back to this quiz, and numbers it (1, 2, 3...). */
    public void addQuestion(Question question) {
        question.setAssessment(this);
        question.setPosition((long) questions.size() + 1);
        questions.add(question);
    }

    /**
     * Removes every question (and, by cascade, their options). Used when a DRAFT is edited:
     * the service flushes the deletes to the database before adding the new questions.
     */
    public void clearQuestions() {
        questions.clear();
    }

    /** Sum of all question points; a score is earned points out of this total. */
    public long getTotalPoints() {
        return questions.stream().mapToLong(Question::getPoints).sum();
    }

    /** Learners may see PUBLISHED and CLOSED quizzes (CLOSED so they can still see their results). */
    public boolean isVisibleToLearners() {
        return AssessmentStatus.VISIBLE_TO_LEARNERS.contains(status);
    }

    /** True if the due date is set and has been reached at the given moment. */
    public boolean isPastDue(OffsetDateTime now) {
        return dueAt != null && !now.isBefore(dueAt);
    }

    /**
     * Can a learner start a new attempt right now? Only when PUBLISHED and before the due date.
     * A PUBLISHED quiz past its due date therefore behaves exactly like a CLOSED one.
     */
    public boolean acceptsNewAttempts(OffsetDateTime now) {
        return status == AssessmentStatus.PUBLISHED && !isPastDue(now);
    }
}
