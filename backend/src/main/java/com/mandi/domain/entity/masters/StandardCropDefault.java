package com.mandi.domain.entity.masters;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.util.UUID;

import com.mandi.domain.entity.base.AuditableEntity;

/**
 * Template bag weight per crop for a mandi (PRD 5.7).
 *
 * <p>Table {@code standard_crop_defaults} - db/migration/V1_03__masters.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "standard_crop_defaults")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class StandardCropDefault extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "mandi_id", nullable = false)
    private Long mandiId;

    @Column(name = "crop_id", nullable = false)
    private Long cropId;

    @Column(name = "bag_weight_kg", nullable = false, precision = 14, scale = 3)
    private BigDecimal bagWeightKg;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "changed_in_version", nullable = false)
    private Integer changedInVersion = 0;

}
