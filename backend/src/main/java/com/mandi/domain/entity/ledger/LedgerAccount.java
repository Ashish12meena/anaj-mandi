package com.mandi.domain.entity.ledger;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.AccountType;

/**
 * The firm's chart of accounts; system accounts are found by system_key (Data Model 8.1).
 *
 * <p>Table {@code ledger_accounts} - db/migration/V1_05__ledger.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "ledger_accounts")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class LedgerAccount extends AuditableEntity {

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "code", nullable = false)
    private String code;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Convert(converter = AccountType.JpaConverter.class)
    @Column(name = "account_type", nullable = false)
    private AccountType accountType;

    @Column(name = "system_key")
    private String systemKey;

    @Column(name = "is_system", nullable = false)
    private boolean isSystem = true;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

}
