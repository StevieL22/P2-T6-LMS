package com.revature.lms.assessment.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.OffsetDateTime;

/**
 * Every assessment table has created_at and updated_at. Instead of repeating them in five
 * entities, they live here once. @MappedSuperclass means "not a table of its own; copy these
 * columns into each entity that extends me".
 */
@MappedSuperclass
@Getter
@SuperBuilder
@NoArgsConstructor
public abstract class TimestampedEntity {

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    /** Runs automatically just before the first INSERT. */
    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    /** Runs automatically just before every UPDATE. */
    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}
