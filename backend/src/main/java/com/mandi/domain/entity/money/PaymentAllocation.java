package com.mandi.domain.entity.money;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.AllocationStatus;

/**
 * Part of a payment settling one purchase, sale or opening balance (PRD 12.3).
 *
 * <p>Table {@code payment_allocations} - db/migration/V1_11__money.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "payment_allocations")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class PaymentAllocation extends AuditableEntity {

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "payment_id", nullable = false)
    private Long paymentId;

    @Column(name = "purchase_id")
    private Long purchaseId;

    @Column(name = "sale_id")
    private Long saleId;

    @Column(name = "opening_balance_entry_id")
    private Long openingBalanceEntryId;

    @Column(name = "amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "allocation_date", nullable = false)
    private LocalDate allocationDate;

    @Convert(converter = AllocationStatus.JpaConverter.class)
    @Column(name = "status", nullable = false)
    private AllocationStatus status = AllocationStatus.ACTIVE;

    @Column(name = "released_by")
    private Long releasedBy;

    @Column(name = "released_at")
    private Instant releasedAt;

}
