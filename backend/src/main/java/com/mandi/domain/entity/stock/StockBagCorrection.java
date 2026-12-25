package com.mandi.domain.entity.stock;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.BagCorrectionReason;
import com.mandi.domain.enums.RecordStatus;

/**
 * The full bags actually counted in a godown; the weight and value do not change (PRD 11.5).
 *
 * <p>Table {@code stock_bag_corrections} - db/migration/V1_09__stock.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * The status and cancellation fields change only through {@link #cancel}
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "stock_bag_corrections")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class StockBagCorrection extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "correction_date", nullable = false)
    private LocalDate correctionDate;

    @Column(name = "godown_id", nullable = false)
    private Long godownId;

    @Column(name = "crop_id", nullable = false)
    private Long cropId;

    /** What the balance held before. */
    @Column(name = "old_count", nullable = false)
    private Integer oldCount;

    /** The full bags counted. */
    @Column(name = "new_count", nullable = false)
    private Integer newCount;

    @Convert(converter = BagCorrectionReason.JpaConverter.class)
    @Column(name = "reason", nullable = false)
    private BagCorrectionReason reason;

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

    /** Cancelled with a reason (PRD 20.3); the row stays, marked cancelled. */
    public void cancel(long userId, Instant at, String reason) {
        if (status != RecordStatus.ACTIVE) {
            throw new IllegalStateException("This bag correction is already cancelled");
        }
        this.status = RecordStatus.CANCELLED;
        this.cancelledBy = userId;
        this.cancelledAt = at;
        this.cancelReason = reason;
        setUpdatedBy(userId);
    }
}
