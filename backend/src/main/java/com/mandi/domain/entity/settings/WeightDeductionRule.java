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
import com.mandi.domain.enums.WeightDeductionBasis;

/**
 * A firm's weight deduction for a mandi, effective-dated (PRD 5.5).
 *
 * <p>Table {@code weight_deduction_rules} - db/migration/V1_06__settings.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "weight_deduction_rules")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class WeightDeductionRule extends AuditableEntity {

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

    @Convert(converter = WeightDeductionBasis.JpaConverter.class)
    @Column(name = "basis", nullable = false)
    private WeightDeductionBasis basis;

    @Column(name = "value", nullable = false, precision = 12, scale = 4)
    private BigDecimal value;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "source_standard_rule_id")
    private Long sourceStandardRuleId;

}
