package com.mandi.domain.entity.masters;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.util.UUID;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.ChargeAppliesTo;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.ExpenseCategoryKey;

/**
 * Template charge of a mandi, copied to firms that add the mandi (PRD 5.1, 5.4).
 *
 * <p>Table {@code standard_charge_rules} - db/migration/V1_03__masters.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "standard_charge_rules")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class StandardChargeRule extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "mandi_id", nullable = false)
    private Long mandiId;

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

    @Convert(converter = ExpenseCategoryKey.JpaConverter.class)
    @Column(name = "expense_category_key")
    private ExpenseCategoryKey expenseCategoryKey;

    @Column(name = "auto_apply", nullable = false)
    private boolean autoApply = true;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "changed_in_version", nullable = false)
    private Integer changedInVersion = 0;

}
