package com.revature.lms.content.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** An ordered section within a course. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA uses this constructor when loading rows.
@Entity
@Table(name = "course_module", schema = "monolith")
public class CourseModule extends ContentTimestamps {

    // PostgreSQL assigns the identity value when this entity is inserted.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "module_id")
    private Long id;

    // M2 owns the course. The existing foreign key checks this ID in PostgreSQL.
    @Setter
    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Setter
    @Column(name = "title", nullable = false, length = 50)
    private String title;

    @Setter
    @Column(name = "description", columnDefinition = "varchar")
    private String description;

    // Positions are unique within a course, including inactive modules.
    @Setter
    @Column(name = "\"position\"", nullable = false)
    private Long position;

    // Soft-deactivated modules are hidden from active curriculum reads.
    @Setter
    @Column(name = "is_active", nullable = false)
    private boolean active;

    public CourseModule(Long courseId, String title, String description, Long position) {
        this.courseId = courseId;
        this.title = title;
        this.description = description;
        this.position = position;
        this.active = true;
    }
}
