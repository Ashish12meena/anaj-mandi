package com.mandi.domain.entity.sales;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.domain.enums.RateUnit;

/**
 * A sale to a client: draft, then confirmed or cancelled (PRD 14).
 *
 * <p>Table {@code sales} - db/migration/V1_08__sales.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * The number, the statuses and who confirmed or cancelled it change only through
 * {@link #confirm}, {@link #cancel} and {@link #paid}; a confirmed sale's charge lines never change.
 */
@Entity
@Table(name = "sales")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class Sale extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Setter(AccessLevel.NONE)
    @Column(name = "sale_no")
    private String saleNo;

    @Setter(AccessLevel.NONE)
    @Column(name = "financial_year")
    private String financialYear;

    @Column(name = "sale_date", nullable = false)
    private LocalDate saleDate;

    @Column(name = "client_id")
    private Long clientId;

    @Column(name = "crop_id")
    private Long cropId;

    @Column(name = "godown_id")
    private Long godownId;

    @Column(name = "firm_mandi_id")
    private Long firmMandiId;

    @Column(name = "bag_count")
    private Integer bagCount;

    @Column(name = "vehicle_no")
    private String vehicleNo;

    @Column(name = "client_ref")
    private String clientRef;

    @Column(name = "notes")
    private String notes;

    @Column(name = "quantity_kg", precision = 14, scale = 3)
    private BigDecimal quantityKg;

    @Column(name = "rate", precision = 14, scale = 4)
    private BigDecimal rate;

    @Convert(converter = RateUnit.JpaConverter.class)
    @Column(name = "rate_unit")
    private RateUnit rateUnit;

    @Column(name = "gross_amount", precision = 14, scale = 2)
    private BigDecimal grossAmount;

    @Column(name = "invoice_deductions_total", precision = 14, scale = 2)
    private BigDecimal invoiceDeductionsTotal;

    @Column(name = "firm_charges_total", precision = 14, scale = 2)
    private BigDecimal firmChargesTotal;

    @Column(name = "net_receivable", precision = 14, scale = 2)
    private BigDecimal netReceivable;

    @Column(name = "cost_per_kg", precision = 18, scale = 6)
    private BigDecimal costPerKg;

    @Column(name = "cost_of_goods", precision = 14, scale = 2)
    private BigDecimal costOfGoods;

    @Column(name = "margin", precision = 14, scale = 2)
    private BigDecimal margin;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "calc_snapshot")
    private String calcSnapshot;

    @Setter(AccessLevel.NONE)
    @Convert(converter = DocumentStatus.JpaConverter.class)
    @Column(name = "status", nullable = false)
    private DocumentStatus status = DocumentStatus.DRAFT;

    @Setter(AccessLevel.NONE)
    @Convert(converter = PaymentStatus.JpaConverter.class)
    @Column(name = "payment_status", nullable = false)
    private PaymentStatus paymentStatus = PaymentStatus.UNPAID;

    @Setter(AccessLevel.NONE)
    @Column(name = "confirmed_by")
    private Long confirmedBy;

    @Setter(AccessLevel.NONE)
    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Setter(AccessLevel.NONE)
    @Column(name = "cancelled_by")
    private Long cancelledBy;

    @Setter(AccessLevel.NONE)
    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Setter(AccessLevel.NONE)
    @Column(name = "cancel_reason")
    private String cancelReason;

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder")
    private List<SaleChargeLine> chargeLines = new ArrayList<>();

    public void addChargeLine(SaleChargeLine chargeLine) {
        requireDraft();
        chargeLines.add(chargeLine);
        chargeLine.setSale(this);
    }

    /** A draft's lines are worked out again on every save; a confirmed sale's never change. */
    public void clearChargeLines() {
        requireDraft();
        chargeLines.forEach(l -> l.setSale(null));
        chargeLines.clear();
    }

    public boolean isDraft() {
        return status == DocumentStatus.DRAFT;
    }

    public boolean isConfirmed() {
        return status == DocumentStatus.CONFIRMED;
    }

    /**
     * Draft -> confirmed (PRD 14.5): the bill number, its financial year, who and when. The use case
     * has already saved the final calculation on the draft.
     */
    public void confirm(String saleNo, String financialYear, Long userId, Instant at) {
        requireDraft();
        if (saleNo == null || financialYear == null || userId == null || at == null) {
            throw new IllegalArgumentException("A confirmed sale has a number, a year, a user and a time");
        }
        this.saleNo = saleNo;
        this.financialYear = financialYear;
        this.confirmedBy = userId;
        this.confirmedAt = at;
        this.status = DocumentStatus.CONFIRMED;
    }

    /**
     * Confirmed -> cancelled (PRD 20.3): the record stays, with who, when and why. Its stock and
     * receipts have been taken back by the use case, so the payment status returns to unpaid.
     */
    public void cancel(Long userId, Instant at, String reason) {
        if (status != DocumentStatus.CONFIRMED) {
            throw new IllegalStateException("Only a confirmed sale can be cancelled, this one is " + status);
        }
        if (userId == null || at == null || reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A cancellation has a user, a time and a reason");
        }
        this.cancelledBy = userId;
        this.cancelledAt = at;
        this.cancelReason = reason;
        this.status = DocumentStatus.CANCELLED;
        this.paymentStatus = PaymentStatus.UNPAID;
    }

    /** Payment status from the amount settled by client receipts (PRD 14.5); never more than the net receivable. */
    public void paid(BigDecimal paidAmount) {
        if (status != DocumentStatus.CONFIRMED) {
            throw new IllegalStateException("Only a confirmed sale is paid");
        }
        int compared = paidAmount.compareTo(netReceivable);
        if (paidAmount.signum() < 0 || compared > 0) {
            throw new IllegalArgumentException("Paid " + paidAmount + " of " + netReceivable);
        }
        this.paymentStatus = paidAmount.signum() == 0 ? PaymentStatus.UNPAID
                : compared == 0 ? PaymentStatus.PAID : PaymentStatus.PARTIALLY_PAID;
    }

    private void requireDraft() {
        if (status != DocumentStatus.DRAFT) {
            throw new IllegalStateException("Only a draft changes its calculation, this sale is " + status);
        }
    }
}
