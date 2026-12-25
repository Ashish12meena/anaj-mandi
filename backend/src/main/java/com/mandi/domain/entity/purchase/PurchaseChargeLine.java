package com.mandi.domain.entity.purchase;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;

/**
 * One charge / deduction line of a purchase, copied from its rule at calculation time (PRD 9.5).
 *
 * <p>Table {@code purchase_charge_lines} - db/migration/V1_07__purchase.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "purchase_charge_lines")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class PurchaseChargeLine extends AuditableEntity {

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_id", nullable = false)
    private Purchase purchase;

    @Column(name = "charge_rule_id")
    private Long chargeRuleId;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "name_hi")
    private String nameHi;

    @Convert(converter = ChargeBasis.JpaConverter.class)
    @Column(name = "basis", nullable = false)
    private ChargeBasis basis;

    @Column(name = "rate", nullable = false, precision = 14, scale = 4)
    private BigDecimal rate;

    @Convert(converter = ChargeTreatment.JpaConverter.class)
    @Column(name = "treatment", nullable = false)
    private ChargeTreatment treatment;

    @Column(name = "expense_category_id")
    private Long expenseCategoryId;

    @Column(name = "base_value", nullable = false, precision = 18, scale = 4)
    private BigDecimal baseValue;

    @Column(name = "calculated_amount_unrounded", nullable = false, precision = 20, scale = 6)
    private BigDecimal calculatedAmountUnrounded;

    @Column(name = "calculated_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal calculatedAmount;

    @Column(name = "is_removed", nullable = false)
    private boolean isRemoved = false;

    @Column(name = "is_overridden", nullable = false)
    private boolean isOverridden = false;

    @Column(name = "override_amount", precision = 14, scale = 2)
    private BigDecimal overrideAmount;

    @Column(name = "override_reason")
    private String overrideReason;

    @Column(name = "final_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal finalAmount;

}
