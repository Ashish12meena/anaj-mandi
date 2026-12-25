package com.mandi.domain.entity.settings;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;

import com.mandi.domain.entity.base.AuditableEntity;

/**
 * A firm's default bag weight per crop (PRD 5.7).
 *
 * <p>Table {@code firm_crop_defaults} - db/migration/V1_06__settings.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "firm_crop_defaults")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class FirmCropDefault extends AuditableEntity {

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "crop_id", nullable = false)
    private Long cropId;

    @Column(name = "bag_weight_kg", nullable = false, precision = 14, scale = 3)
    private BigDecimal bagWeightKg;

}
