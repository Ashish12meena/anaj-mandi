package com.mandi.domain.entity.period;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.time.LocalDate;

import com.mandi.domain.entity.base.BaseEntity;
import com.mandi.domain.enums.LockEventType;

/**
 * History of every lock, unlock and year close. Append-only (PRD 20.4).
 *
 * <p>Table {@code lock_events} - db/migration/V1_12__period.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "lock_events")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class LockEvent extends BaseEntity {

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Convert(converter = LockEventType.JpaConverter.class)
    @Column(name = "event_type", nullable = false)
    private LockEventType eventType;

    @Column(name = "old_lock_date")
    private LocalDate oldLockDate;

    @Column(name = "new_lock_date")
    private LocalDate newLockDate;

    @Column(name = "financial_year")
    private String financialYear;

    @Column(name = "reason")
    private String reason;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "at", nullable = false)
    private Instant at;

    @PrePersist
    protected void onCreateLockEvent() {
        Instant now = Instant.now();
        if (at == null) {
            at = now;
        }
    }
}
