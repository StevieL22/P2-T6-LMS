package com.revature.lms.content.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Tracks one lesson for one enrollment. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA uses this constructor when loading rows.
@Entity
@Table(name = "lesson_progress", schema = "monolith")
public class LessonProgress extends ContentTimestamps {

    // PostgreSQL assigns the identity value when this entity is inserted.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "progress_id")
    private Long id;

    // M4 owns enrollments. PostgreSQL allows only one row per enrollment and lesson.
    @Setter
    @Column(name = "enrollment_id", nullable = false)
    private Long enrollmentId;

    @Setter
    @Column(name = "lesson_id", nullable = false)
    private Long lessonId;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "varchar")
    private LessonProgressStatus status;

    @Setter
    @Column(name = "started_at")
    private Instant startedAt;

    // The database requires a start time at or before completion when this is set.
    @Setter
    @Column(name = "completed_at")
    private Instant completedAt;

    public LessonProgress(Long enrollmentId, Long lessonId, LessonProgressStatus status, Instant startedAt, Instant completedAt) {
        this.enrollmentId = enrollmentId;
        this.lessonId = lessonId;
        this.status = status;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
    }
}
