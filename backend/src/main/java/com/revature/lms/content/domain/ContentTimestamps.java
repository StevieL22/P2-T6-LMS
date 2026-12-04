package com.revature.lms.content.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

import lombok.Getter;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

/** Shares the audit column mappings across the four existing content tables. */
@Getter
@MappedSuperclass
public abstract class ContentTimestamps {

    // PostgreSQL assigns both timestamps on insert. @Generated reads them back on flush.
    @Generated(event = EventType.INSERT)
    @ColumnDefault("CURRENT_TIMESTAMP")
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    // PostgreSQL's update trigger replaces this value whenever a row changes.
    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @ColumnDefault("CURRENT_TIMESTAMP")
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;
}
