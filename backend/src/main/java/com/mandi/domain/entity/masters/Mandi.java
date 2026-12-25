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
import java.time.Instant;
import java.util.UUID;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.AmountWeightBasis;
import com.mandi.domain.enums.PartBagMode;

/**
 * A supported mandi, maintained by the platform administrator; one is the app default (PRD 5.1).
 *
 * <p>Table {@code mandis} - db/migration/V1_03__masters.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "mandis")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class Mandi extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "name_hi")
    private String nameHi;

    @Column(name = "state")
    private String state;

    @Column(name = "district")
    private String district;

    @Column(name = "city")
    private String city;

    @Column(name = "address")
    private String address;

    @Column(name = "contact")
    private String contact;

    @Convert(converter = AmountWeightBasis.JpaConverter.class)
    @Column(name = "amount_weight_basis", nullable = false)
    private AmountWeightBasis amountWeightBasis = AmountWeightBasis.NET_WEIGHT;

    @Column(name = "is_app_default", nullable = false)
    private boolean isAppDefault = false;

    @Convert(converter = PartBagMode.JpaConverter.class)
    @Column(name = "part_bag_mode", nullable = false)
    private PartBagMode partBagMode = PartBagMode.NEVER;

    /** Required when {@code partBagMode} is FROM_KG, otherwise null. */
    @Column(name = "part_bag_min_kg", precision = 14, scale = 3)
    private BigDecimal partBagMinKg;

    /** The last published version of the standard settings; 0 = never published. */
    @Column(name = "standard_settings_version", nullable = false)
    private Integer standardSettingsVersion = 0;

    @Column(name = "standard_settings_published_at")
    private Instant standardSettingsPublishedAt;

    @Column(name = "standard_settings_edited_at")
    private Instant standardSettingsEditedAt;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

}
