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
 * <p>Table {@code sales} - sql/v1/08_sales.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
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

    @Column(name = "sale_no")
    private String saleNo;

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

    @Convert(converter = DocumentStatus.JpaConverter.class)
    @Column(name = "status", nullable = false)
    private DocumentStatus status = DocumentStatus.DRAFT;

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

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder")
    private List<SaleChargeLine> chargeLines = new ArrayList<>();

    public void addChargeLine(SaleChargeLine chargeLine) {
        chargeLines.add(chargeLine);
        chargeLine.setSale(this);
    }

    public void removeChargeLine(SaleChargeLine chargeLine) {
        chargeLines.remove(chargeLine);
        chargeLine.setSale(null);
    }
}
