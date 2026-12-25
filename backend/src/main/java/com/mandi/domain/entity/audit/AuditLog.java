package com.mandi.domain.entity.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;

import com.mandi.domain.entity.base.BaseEntity;
import com.mandi.domain.enums.AuditAction;

/**
 * Who changed what and when. Append-only; never contains an OTP or password (PRD 20.1).
 *
 * <p>Table {@code audit_log} - db/migration/V1_13__audit.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "audit_log")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class AuditLog extends BaseEntity {

    @Column(name = "firm_id")
    private Long firmId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "entity_type", nullable = false)
    private String entityType;

    @Column(name = "entity_id")
    private Long entityId;

    @Convert(converter = AuditAction.JpaConverter.class)
    @Column(name = "action", nullable = false)
    private AuditAction action;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "before")
    private String before;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "after")
    private String after;

    @Column(name = "reason")
    private String reason;

    @Column(name = "at", nullable = false)
    private Instant at;

    @PrePersist
    protected void onCreateAuditLog() {
        Instant now = Instant.now();
        if (at == null) {
            at = now;
        }
    }
}
