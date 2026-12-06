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
 * <p>Table {@code purchases} - sql/v1/07_purchase.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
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

    @Column(name = "purchase_no")
    private String purchaseNo;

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

    @Convert(converter = DocumentStatus.JpaConverter.class)
    @Column(name = "status", nullable = false)
    private DocumentStatus status = DocumentStatus.DRAFT;

    @Convert(converter = StockStatus.JpaConverter.class)
    @Column(name = "stock_status", nullable = false)
    private StockStatus stockStatus = StockStatus.NOT_RECEIVED;

    @Convert(converter = PaymentStatus.JpaConverter.class)
    @Column(name = "payment_status", nullable = false)
    private PaymentStatus paymentStatus = PaymentStatus.UNPAID;

    @Column(name = "confirmed_by")
    private Long confirmedBy;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "cancelled_by")
    private Long cancelledBy;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancel_reason")
    private String cancelReason;

    @OneToMany(mappedBy = "purchase", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder")
    private List<PurchaseChargeLine> chargeLines = new ArrayList<>();

    public void addChargeLine(PurchaseChargeLine chargeLine) {
        chargeLines.add(chargeLine);
        chargeLine.setPurchase(this);
    }

    public void removeChargeLine(PurchaseChargeLine chargeLine) {
        chargeLines.remove(chargeLine);
        chargeLine.setPurchase(null);
    }
}
