package com.mandi.domain.entity.purchase;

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
import com.mandi.domain.enums.BagWeightSource;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.domain.enums.RateUnit;
import com.mandi.domain.enums.StockStatus;
import com.mandi.domain.enums.WeightInputMode;

/**
 * A purchase from a farmer: draft, then confirmed (numbered, posted) or cancelled (PRD 9).
 *
 * <p>Table {@code purchases} - db/migration/V1_07__purchase.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 *
 * <p>The number, the statuses and who confirmed or cancelled change only through
 * {@link #confirm}, {@link #cancel}, {@link #received} and {@link #paid}. Inputs and results
 * still have setters: only the purchase use cases write them, and only on a draft (a confirmed
 * purchase's charge lines cannot change at all, see {@link #addChargeLine}).
 */
@Entity
@Table(name = "purchases")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class Purchase extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Setter(AccessLevel.NONE)
    @Column(name = "purchase_no")
    private String purchaseNo;

    @Setter(AccessLevel.NONE)
    @Column(name = "financial_year")
    private String financialYear;

    @Column(name = "purchase_date", nullable = false)
    private LocalDate purchaseDate;

    @Column(name = "firm_mandi_id", nullable = false)
    private Long firmMandiId;

    @Column(name = "farmer_id")
    private Long farmerId;

    @Column(name = "crop_id")
    private Long cropId;

    @Column(name = "godown_id")
    private Long godownId;

    @Column(name = "variety")
    private String variety;

    @Column(name = "moisture_percent", precision = 7, scale = 4)
    private BigDecimal moisturePercent;

    @Column(name = "quality_note")
    private String qualityNote;

    @Column(name = "lot_ref")
    private String lotRef;

    @Column(name = "vehicle_no")
    private String vehicleNo;

    @Column(name = "vehicle_count", nullable = false)
    private Integer vehicleCount = 1;

    @Column(name = "weighment_ref")
    private String weighmentRef;

    @Column(name = "notes")
    private String notes;

    @Convert(converter = WeightInputMode.JpaConverter.class)
    @Column(name = "weight_input_mode", nullable = false)
    private WeightInputMode weightInputMode = WeightInputMode.BAGS;

    @Column(name = "bag_count")
    private Integer bagCount;

    @Column(name = "bag_weight_kg", precision = 14, scale = 3)
    private BigDecimal bagWeightKg;

    @Convert(converter = BagWeightSource.JpaConverter.class)
    @Column(name = "bag_weight_source")
    private BagWeightSource bagWeightSource;

    /** Bags mode only: loose weight of a part-filled bag, added to bag count x bag weight. */
    @Column(name = "extra_weight_kg", precision = 14, scale = 3)
    private BigDecimal extraWeightKg;

    @Column(name = "actual_weight_kg", precision = 14, scale = 3)
    private BigDecimal actualWeightKg;

    @Column(name = "gross_weight_kg_unrounded", precision = 20, scale = 6)
    private BigDecimal grossWeightKgUnrounded;

    @Column(name = "gross_weight_kg", precision = 14, scale = 3)
    private BigDecimal grossWeightKg;

    @Column(name = "weight_deduction_kg_unrounded", precision = 20, scale = 6)
    private BigDecimal weightDeductionKgUnrounded;

    @Column(name = "weight_deduction_kg", precision = 14, scale = 3)
    private BigDecimal weightDeductionKg;

    @Column(name = "net_weight_kg_unrounded", precision = 20, scale = 6)
    private BigDecimal netWeightKgUnrounded;

    @Column(name = "net_weight_kg", precision = 14, scale = 3)
    private BigDecimal netWeightKg;

    @Column(name = "amount_weight_kg", precision = 14, scale = 3)
    private BigDecimal amountWeightKg;

    @Column(name = "rate", precision = 14, scale = 4)
    private BigDecimal rate;

    @Convert(converter = RateUnit.JpaConverter.class)
    @Column(name = "rate_unit")
    private RateUnit rateUnit;

    @Column(name = "gross_amount_unrounded", precision = 20, scale = 6)
    private BigDecimal grossAmountUnrounded;

    @Column(name = "gross_amount", precision = 14, scale = 2)
    private BigDecimal grossAmount;

    @Column(name = "farmer_deductions_total", precision = 14, scale = 2)
    private BigDecimal farmerDeductionsTotal;

    @Column(name = "firm_charges_total", precision = 14, scale = 2)
    private BigDecimal firmChargesTotal;

    @Column(name = "net_payable_unrounded", precision = 20, scale = 6)
    private BigDecimal netPayableUnrounded;

    @Column(name = "net_payable", precision = 14, scale = 2)
    private BigDecimal netPayable;

    @Column(name = "cost_per_kg", precision = 18, scale = 6)
    private BigDecimal costPerKg;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "calc_snapshot")
    private String calcSnapshot;

    @Setter(AccessLevel.NONE)
    @Convert(converter = DocumentStatus.JpaConverter.class)
    @Column(name = "status", nullable = false)
    private DocumentStatus status = DocumentStatus.DRAFT;

    @Setter(AccessLevel.NONE)
    @Convert(converter = StockStatus.JpaConverter.class)
    @Column(name = "stock_status", nullable = false)
    private StockStatus stockStatus = StockStatus.NOT_RECEIVED;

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

    @OneToMany(mappedBy = "purchase", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder")
    private List<PurchaseChargeLine> chargeLines = new ArrayList<>();

    public void addChargeLine(PurchaseChargeLine chargeLine) {
        requireDraft();
        chargeLines.add(chargeLine);
        chargeLine.setPurchase(this);
    }

    /** A draft's lines are worked out again on every save; a confirmed purchase's never change. */
    public void clearChargeLines() {
        requireDraft();
        chargeLines.forEach(l -> l.setPurchase(null));
        chargeLines.clear();
    }

    public boolean isDraft() {
        return status == DocumentStatus.DRAFT;
    }

    public boolean isConfirmed() {
        return status == DocumentStatus.CONFIRMED;
    }

    /**
     * Draft -> confirmed (PRD 9.8): the bill number, its financial year, who and when. The use case
     * has already saved the final calculation on the draft.
     */
    public void confirm(String purchaseNo, String financialYear, Long userId, Instant at) {
        requireDraft();
        if (purchaseNo == null || financialYear == null || userId == null || at == null) {
            throw new IllegalArgumentException("A confirmed purchase has a number, a year, a user and a time");
        }
        this.purchaseNo = purchaseNo;
        this.financialYear = financialYear;
        this.confirmedBy = userId;
        this.confirmedAt = at;
        this.status = DocumentStatus.CONFIRMED;
    }

    /**
     * Confirmed -> cancelled (PRD 20.3): the record stays, with who, when and why. Its stock and
     * payments have been taken back by the use case, so both statuses return to the start.
     */
    public void cancel(Long userId, Instant at, String reason) {
        if (status != DocumentStatus.CONFIRMED) {
            throw new IllegalStateException("Only a confirmed purchase can be cancelled, this one is " + status);
        }
        if (userId == null || at == null || reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A cancellation has a user, a time and a reason");
        }
        this.cancelledBy = userId;
        this.cancelledAt = at;
        this.cancelReason = reason;
        this.status = DocumentStatus.CANCELLED;
        this.stockStatus = StockStatus.NOT_RECEIVED;
        this.paymentStatus = PaymentStatus.UNPAID;
    }

    /** Stock status from the kg received so far (PRD 11.2); never more than the net weight. */
    public void received(BigDecimal receivedKg) {
        if (status != DocumentStatus.CONFIRMED) {
            throw new IllegalStateException("Stock is received only for a confirmed purchase");
        }
        int compared = receivedKg.compareTo(netWeightKg);
        if (receivedKg.signum() < 0 || compared > 0) {
            throw new IllegalArgumentException("Received " + receivedKg + " kg of " + netWeightKg + " kg");
        }
        this.stockStatus = receivedKg.signum() == 0 ? StockStatus.NOT_RECEIVED
                : compared == 0 ? StockStatus.RECEIVED : StockStatus.PARTIALLY_RECEIVED;
    }

    /** Payment status from the amount settled by payments (PRD 12.3); never more than the net payable. */
    public void paid(BigDecimal paidAmount) {
        if (status != DocumentStatus.CONFIRMED) {
            throw new IllegalStateException("Only a confirmed purchase is paid");
        }
        int compared = paidAmount.compareTo(netPayable);
        if (paidAmount.signum() < 0 || compared > 0) {
            throw new IllegalArgumentException("Paid " + paidAmount + " of " + netPayable);
        }
        this.paymentStatus = paidAmount.signum() == 0 ? PaymentStatus.UNPAID
                : compared == 0 ? PaymentStatus.PAID : PaymentStatus.PARTIALLY_PAID;
    }

    private void requireDraft() {
        if (status != DocumentStatus.DRAFT) {
            throw new IllegalStateException("Only a draft changes its calculation, this purchase is " + status);
        }
    }
}
