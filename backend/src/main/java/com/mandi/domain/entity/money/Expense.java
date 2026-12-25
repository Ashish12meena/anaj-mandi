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
 * <p>Table {@code expenses} - db/migration/V1_11__money.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Whether it is paid and whether it is cancelled change only through {@link #paidBy} and
 * {@link #cancel} (docs/architecture.md section 4.4).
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

    @Setter(AccessLevel.NONE)
    @Convert(converter = ExpensePaymentStatus.JpaConverter.class)
    @Column(name = "payment_status", nullable = false)
    private ExpensePaymentStatus paymentStatus = ExpensePaymentStatus.UNPAID;

    @Setter(AccessLevel.NONE)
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

    public boolean isPaid() {
        return paymentStatus == ExpensePaymentStatus.PAID;
    }

    /** Made from a charge line paid by the firm on a purchase or sale (PRD 15.4): it goes with that bill. */
    public boolean isFromBill() {
        return purchaseChargeLineId != null || saleChargeLineId != null;
    }

    /** Unpaid -> paid by this expense payment (PRD 15.3). */
    public void paidBy(long paymentId, Long userId) {
        if (status != RecordStatus.ACTIVE || paymentStatus != ExpensePaymentStatus.UNPAID) {
            throw new IllegalStateException("Only an active unpaid expense can be paid, this one is " + status + "/" + paymentStatus);
        }
        this.paymentId = paymentId;
        this.paymentStatus = ExpensePaymentStatus.PAID;
        setUpdatedBy(userId);
    }

    /** Active -> cancelled (PRD 20.3): the record stays, with who, when and why. */
    public void cancel(Long userId, Instant at, String reason) {
        if (status != RecordStatus.ACTIVE) {
            throw new IllegalStateException("Only an active expense can be cancelled, this one is " + status);
        }
        if (userId == null || at == null || reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A cancellation has a user, a time and a reason");
        }
        this.cancelledBy = userId;
        this.cancelledAt = at;
        this.cancelReason = reason;
        this.status = RecordStatus.CANCELLED;
        setUpdatedBy(userId);
    }
}
