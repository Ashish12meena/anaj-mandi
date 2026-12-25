package com.mandi.domain.entity.masters;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.UUID;

import com.mandi.domain.entity.base.AuditableEntity;

/**
 * A crop: system crop (firm_id null) or one added by a firm (PRD 6).
 *
 * <p>Table {@code crops} - db/migration/V1_03__masters.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "crops")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class Crop extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id")
    private Long firmId;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "name_hi")
    private String nameHi;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

}
