package com.mandi.domain.entity.parties;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.UUID;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.PartyType;

/**
 * A farmer or a client (mill) of a firm (PRD 7).
 *
 * <p>Table {@code parties} - db/migration/V1_04__parties.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "parties")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class Party extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Convert(converter = PartyType.JpaConverter.class)
    @Column(name = "party_type", nullable = false)
    private PartyType partyType;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "mobile")
    private String mobile;

    @Column(name = "email")
    private String email;

    @Column(name = "village_city")
    private String villageCity;

    @Column(name = "address")
    private String address;

    @Column(name = "district")
    private String district;

    @Column(name = "state")
    private String state;

    @Column(name = "notes")
    private String notes;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

}
