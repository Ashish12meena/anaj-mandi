package com.mandi.domain.entity.stock;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Cached stock per godown + crop; never below zero; rebuildable from movements (Data Model 7.6).
 *
 * <p>Table {@code stock_balances} - db/migration/V1_09__stock.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "stock_balances")
@IdClass(StockBalanceId.class)
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true)
public class StockBalance {

    @Id
    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Id
    @Column(name = "godown_id", nullable = false)
    private Long godownId;

    @Id
    @Column(name = "crop_id", nullable = false)
    private Long cropId;

    @Column(name = "quantity_kg", nullable = false, precision = 14, scale = 3)
    private BigDecimal quantityKg = BigDecimal.ZERO;

    @Column(name = "bag_count", nullable = false)
    private Integer bagCount = 0;

    @Column(name = "total_value", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalValue = BigDecimal.ZERO;

    @Column(name = "avg_cost_per_kg", nullable = false, precision = 18, scale = 6)
    private BigDecimal avgCostPerKg = BigDecimal.ZERO;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreateStockBalance() {
        Instant now = Instant.now();
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdateStockBalance() {
        updatedAt = Instant.now();
    }
}
