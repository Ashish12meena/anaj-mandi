package com.mandi.domain.entity.stock;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.AdjustmentReason;
import com.mandi.domain.enums.RecordStatus;

/**
 * Owner's stock correction (moisture loss, damage, count) at average cost (PRD 11.5).
 *
 * <p>Table {@code stock_adjustments} - db/migration/V1_09__stock.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * The status and cancellation fields change only through {@link #cancel}
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "stock_adjustments")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class StockAdjustment extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "adjustment_date", nullable = false)
    private LocalDate adjustmentDate;

    @Column(name = "godown_id", nullable = false)
    private Long godownId;

    @Column(name = "crop_id", nullable = false)
    private Long cropId;

    @Column(name = "quantity_kg", nullable = false, precision = 14, scale = 3)
    private BigDecimal quantityKg;

    @Column(name = "cost_per_kg", nullable = false, precision = 18, scale = 6)
    private BigDecimal costPerKg;

    @Column(name = "value", nullable = false, precision = 14, scale = 2)
    private BigDecimal value;

    @Convert(converter = AdjustmentReason.JpaConverter.class)
    @Column(name = "reason", nullable = false)
    private AdjustmentReason reason;

    @Column(name = "notes")
    private String notes;

    @Setter(AccessLevel.NONE)
    @Convert(converter = RecordStatus.JpaConverter.class)
    @Column(name = "status", nullable = false)
    private RecordStatus status = RecordStatus.ACTIVE;

    @Setter(AccessLevel.NONE)
    @Column(name = "cancelled_by")
    private Long cancelledBy;

    @Setter(AccessLevel.NONE)
    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Setter(AccessLevel.NONE)
    @Column(name = "cancel_reason")
    private String cancelReason;

    public boolean isActive() {
        return status == RecordStatus.ACTIVE;
    }

    /** Cancelled by an owner with a reason (PRD 20.3); the row stays, marked cancelled. */
    public void cancel(long userId, Instant at, String reason) {
        if (status != RecordStatus.ACTIVE) {
            throw new IllegalStateException("This adjustment is already cancelled");
        }
        this.status = RecordStatus.CANCELLED;
        this.cancelledBy = userId;
        this.cancelledAt = at;
        this.cancelReason = reason;
        setUpdatedBy(userId);
    }
}
