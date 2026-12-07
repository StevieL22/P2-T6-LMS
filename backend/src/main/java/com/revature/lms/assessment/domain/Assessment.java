package com.revature.lms.assessment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Entity
@Table(name = "assessment", schema = "monolith")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Assessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "assessment_id")
    private Long id;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "title", nullable = false, columnDefinition = "varchar")
    @Setter
    private String title;

    @Column(name = "description", columnDefinition = "text")
    @Setter
    private String description;

    @Column(name = "passing_score", nullable = false)
    private Long passMarkPercent;

    @Column(name = "time_limit_minutes")
    private Integer timeLimitMinutes;

    @Column(name = "max_attempts")
    private Long maxAttempts;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "varchar(20)")
    @Setter
    private AssessmentStatus status;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    @Setter
    private OffsetDateTime updatedAt;

    @Column(name = "created_by")
    private Long createdBy;

    public Assessment(Long courseId, String title, String description, int passMarkPercent,
                      Integer timeLimitMinutes, Integer maxAttempts, Long createdBy) {
        this.courseId = courseId;
        this.title = title;
        this.description = description;
        this.passMarkPercent = (long) passMarkPercent;
        this.timeLimitMinutes = timeLimitMinutes;
        this.maxAttempts = maxAttempts == null ? null : maxAttempts.longValue();
        this.status = AssessmentStatus.DRAFT;
        this.createdBy = createdBy;
    }

    @PrePersist
    void prePersist() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }
}
