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

/** Stores metadata for a supplementary resource attached to a lesson. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA uses this constructor when loading rows.
@Entity
@Table(name = "lesson_resource", schema = "monolith")
public class LessonResource extends ContentTimestamps {

    // PostgreSQL assigns the identity value when this entity is inserted.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "resource_id")
    private Long id;

    @Setter
    @Column(name = "lesson_id", nullable = false)
    private Long lessonId;

    @Setter
    @Column(name = "title", nullable = false, columnDefinition = "varchar")
    private String title;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(name = "resource_type", nullable = false, columnDefinition = "varchar")
    private ResourceType resourceType;

    // The database stores a reference to the resource.
    @Setter
    @Column(name = "resource_url", nullable = false, columnDefinition = "varchar")
    private String resourceUrl;

    @Setter
    @Column(name = "\"position\"", nullable = false)
    private Long position;

    public LessonResource(Long lessonId, String title, ResourceType resourceType, String resourceUrl, Long position) {
        this.lessonId = lessonId;
        this.title = title;
        this.resourceType = resourceType;
        this.resourceUrl = resourceUrl;
        this.position = position;
    }
}
