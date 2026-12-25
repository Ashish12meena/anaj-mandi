package com.mandi.domain.entity.settings;

import jakarta.persistence.Column;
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

/**
 * A firm's bag weight per crop for a mandi, effective-dated (PRD 5.7).
 *
 * <p>Table {@code mandi_crop_defaults} - db/migration/V1_06__settings.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "mandi_crop_defaults")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class MandiCropDefault extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "firm_mandi_id", nullable = false)
    private Long firmMandiId;

    @Column(name = "crop_id", nullable = false)
    private Long cropId;

    @Column(name = "bag_weight_kg", nullable = false, precision = 14, scale = 3)
    private BigDecimal bagWeightKg;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "source_standard_rule_id")
    private Long sourceStandardRuleId;

}
