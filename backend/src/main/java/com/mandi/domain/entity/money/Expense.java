package com.mandi.domain.entity.money;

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
import com.mandi.domain.enums.ExpensePaymentStatus;
import com.mandi.domain.enums.RecordStatus;

/**
 * An expense, paid or unpaid (PRD 15).
 *
 * <p>Table {@code expenses} - sql/v1/11_money.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "expenses")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class Expense extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "voucher_no", nullable = false)
    private String voucherNo;

    @Column(name = "financial_year", nullable = false)
    private String financialYear;

    @Column(name = "expense_date", nullable = false)
    private LocalDate expenseDate;

    @Column(name = "expense_category_id", nullable = false)
    private Long expenseCategoryId;

    @Column(name = "amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "payee_name")
    private String payeeName;

    @Convert(converter = ExpensePaymentStatus.JpaConverter.class)
    @Column(name = "payment_status", nullable = false)
    private ExpensePaymentStatus paymentStatus = ExpensePaymentStatus.UNPAID;

    @Column(name = "payment_id")
    private Long paymentId;

    @Column(name = "purchase_id")
    private Long purchaseId;

    @Column(name = "sale_id")
    private Long saleId;

    @Column(name = "godown_id")
    private Long godownId;

    @Column(name = "party_id")
    private Long partyId;

    @Column(name = "purchase_charge_line_id")
    private Long purchaseChargeLineId;

    @Column(name = "sale_charge_line_id")
    private Long saleChargeLineId;

    @Column(name = "description")
    private String description;

    @Convert(converter = RecordStatus.JpaConverter.class)
    @Column(name = "status", nullable = false)
    private RecordStatus status = RecordStatus.ACTIVE;

    @Column(name = "cancelled_by")
    private Long cancelledBy;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancel_reason")
    private String cancelReason;

}
