package com.mandi.domain.entity.stock;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.mandi.domain.entity.base.BaseEntity;
import com.mandi.domain.enums.MovementType;
import com.mandi.domain.enums.StockSourceType;

/**
 * One stock movement. Source of truth for quantity; append-only (Data Model 7.6).
 *
 * <p>Table {@code stock_movements} - db/migration/V1_09__stock.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "stock_movements")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class StockMovement extends BaseEntity {

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "godown_id", nullable = false)
    private Long godownId;

    @Column(name = "crop_id", nullable = false)
    private Long cropId;

    @Column(name = "movement_date", nullable = false)
    private LocalDate movementDate;

    @Convert(converter = MovementType.JpaConverter.class)
    @Column(name = "movement_type", nullable = false)
    private MovementType movementType;

    @Column(name = "quantity_kg", nullable = false, precision = 14, scale = 3)
    private BigDecimal quantityKg;

    @Column(name = "bag_count")
    private Integer bagCount;

    @Column(name = "cost_per_kg", nullable = false, precision = 18, scale = 6)
    private BigDecimal costPerKg;

    @Column(name = "total_cost", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalCost;

    @Convert(converter = StockSourceType.JpaConverter.class)
    @Column(name = "source_type", nullable = false)
    private StockSourceType sourceType;

    @Column(name = "source_id", nullable = false)
    private Long sourceId;

    @Column(name = "reverses_movement_id")
    private Long reversesMovementId;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreateStockMovement() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
    }
}
