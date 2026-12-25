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
import com.mandi.domain.enums.RoundingMethod;
import com.mandi.domain.enums.RoundingTarget;

/**
 * Template rounding rule of a mandi (PRD 5.6).
 *
 * <p>Table {@code standard_rounding_rules} - db/migration/V1_03__masters.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "standard_rounding_rules")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class StandardRoundingRule extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "mandi_id", nullable = false)
    private Long mandiId;

    @Convert(converter = RoundingTarget.JpaConverter.class)
    @Column(name = "target", nullable = false)
    private RoundingTarget target;

    @Column(name = "precision", nullable = false, precision = 12, scale = 4)
    private BigDecimal precision;

    @Convert(converter = RoundingMethod.JpaConverter.class)
    @Column(name = "mode", nullable = false)
    private RoundingMethod mode;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "changed_in_version", nullable = false)
    private Integer changedInVersion = 0;

}
