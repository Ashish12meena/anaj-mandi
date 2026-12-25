package com.mandi.domain.entity.settings;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.AmountWeightBasis;
import com.mandi.domain.enums.PartBagMode;

/**
 * A mandi the firm works in, with its own copy of the settings (PRD 5.3).
 *
 * <p>Table {@code firm_mandis} - db/migration/V1_06__settings.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "firm_mandis")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class FirmMandi extends AuditableEntity {

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "mandi_id", nullable = false)
    private Long mandiId;

    @Column(name = "is_default", nullable = false)
    private boolean isDefault = false;

    @Convert(converter = AmountWeightBasis.JpaConverter.class)
    @Column(name = "amount_weight_basis", nullable = false)
    private AmountWeightBasis amountWeightBasis = AmountWeightBasis.NET_WEIGHT;

    @Convert(converter = PartBagMode.JpaConverter.class)
    @Column(name = "part_bag_mode", nullable = false)
    private PartBagMode partBagMode = PartBagMode.NEVER;

    /** Required when {@code partBagMode} is FROM_KG, otherwise null. */
    @Column(name = "part_bag_min_kg", precision = 14, scale = 3)
    private BigDecimal partBagMinKg;

    @Column(name = "applied_standard_version", nullable = false)
    private Integer appliedStandardVersion = 0;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

}
