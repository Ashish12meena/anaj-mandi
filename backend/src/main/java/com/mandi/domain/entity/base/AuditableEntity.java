package com.mandi.domain.entity.base;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

/**
 * Who created / last changed a row, and when ({@code created_by, created_at, updated_by,
 * updated_at} in sql/v1). The times are set here; the user ids are set by the use case
 * from the command's actor (never read from a thread-local below the controller).
 */
@MappedSuperclass
@Getter
@ToString(callSuper = true, onlyExplicitlyIncluded = true)
public abstract class AuditableEntity extends BaseEntity {

    @Setter
    @Column(name = "created_by", updatable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Setter
    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreateAudit() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdateAudit() {
        updatedAt = Instant.now();
    }
}
