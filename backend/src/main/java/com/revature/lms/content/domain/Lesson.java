package com.revature.lms.content.domain;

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

/** An ordered unit of learning within a course module. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA uses this constructor when loading rows.
@Entity
@Table(name = "lesson", schema = "monolith")
public class Lesson extends ContentTimestamps {

    // PostgreSQL assigns the identity value when this entity is inserted.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "lesson_id")
    private Long id;

    // The parent module ID also scopes lesson ordering.
    @Setter
    @Column(name = "module_id", nullable = false)
    private Long moduleId;

    @Setter
    @Column(name = "title", nullable = false, columnDefinition = "varchar")
    private String title;

    @Setter
    @Column(name = "content", columnDefinition = "varchar")
    private String content;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(name = "lesson_type", nullable = false, columnDefinition = "varchar")
    private LessonType lessonType;

    @Setter
    @Column(name = "\"position\"", nullable = false)
    private Long position;

    // Only active required lessons count toward content completion.
    @Setter
    @Column(name = "is_required", nullable = false)
    private boolean required;

    @Setter
    @Column(name = "is_active", nullable = false)
    private boolean active;

    public Lesson(Long moduleId, String title, String content, LessonType lessonType, Long position, boolean required) {
        this.moduleId = moduleId;
        this.title = title;
        this.content = content;
        this.lessonType = lessonType;
        this.position = position;
        this.required = required;
        this.active = true;
    }
}
