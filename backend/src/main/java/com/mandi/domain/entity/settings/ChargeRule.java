package com.mandi.domain.entity.settings;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.ChargeAppliesTo;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;

/**
 * A firm's charge for a mandi, effective-dated. A change closes the old row and adds a new one (PRD 5.4).
 *
 * <p>Table {@code charge_rules} - db/migration/V1_06__settings.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "charge_rules")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class ChargeRule extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "firm_mandi_id", nullable = false)
    private Long firmMandiId;

    @Column(name = "crop_id")
    private Long cropId;

    @Convert(converter = ChargeAppliesTo.JpaConverter.class)
    @Column(name = "applies_to", nullable = false)
    private ChargeAppliesTo appliesTo;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "name_hi")
    private String nameHi;

    @Column(name = "description")
    private String description;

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

    @Column(name = "auto_apply", nullable = false)
    private boolean autoApply = true;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "source_standard_rule_id")
    private Long sourceStandardRuleId;

}
