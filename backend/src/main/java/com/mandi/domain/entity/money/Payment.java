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
import com.mandi.domain.enums.DocSeries;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.RecordStatus;

/**
 * Every movement of firm money: farmer payments, client receipts, expenses, owner money, transfers (PRD 12-13).
 *
 * <p>Table {@code payments} - db/migration/V1_11__money.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "payments")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class Payment extends AuditableEntity {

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

    @Column(name = "payment_date", nullable = false)
    private LocalDate paymentDate;

    @Convert(converter = PaymentKind.JpaConverter.class)
    @Column(name = "kind", nullable = false)
    private PaymentKind kind;

    /** Worked out by the database (generated column); read-only here. */
    @Setter(AccessLevel.NONE)
    @Convert(converter = DocSeries.JpaConverter.class)
    @Column(name = "doc_series", insertable = false, updatable = false)
    private DocSeries docSeries;

    @Column(name = "money_account_id", nullable = false)
    private Long moneyAccountId;

    @Column(name = "to_money_account_id")
    private Long toMoneyAccountId;

    @Column(name = "party_id")
    private Long partyId;

    @Column(name = "amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Convert(converter = PaymentMode.JpaConverter.class)
    @Column(name = "mode", nullable = false)
    private PaymentMode mode;

    @Column(name = "reference")
    private String reference;

    @Column(name = "notes")
    private String notes;

    @Convert(converter = RecordStatus.JpaConverter.class)
    @Column(name = "status", nullable = false)
    private RecordStatus status = RecordStatus.ACTIVE;

    @Column(name = "cancelled_by")
    private Long cancelledBy;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancel_reason")
    private String cancelReason;

    public boolean isActive() {
        return status == RecordStatus.ACTIVE;
    }

    /** Active -> cancelled (PRD 20.3): the record stays, with who, when and why. */
    public void cancel(Long userId, Instant at, String reason) {
        if (status != RecordStatus.ACTIVE) {
            throw new IllegalStateException("Only an active payment can be cancelled, this one is " + status);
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
