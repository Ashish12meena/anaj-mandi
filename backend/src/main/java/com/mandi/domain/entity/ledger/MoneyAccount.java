package com.mandi.domain.entity.ledger;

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
import com.mandi.domain.enums.MoneyAccountType;

/**
 * A cash or bank account of the firm, each with its own ledger account (PRD 13.2).
 *
 * <p>Table {@code money_accounts} - db/migration/V1_05__ledger.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "money_accounts")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class MoneyAccount extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "name", nullable = false)
    private String name;

    @Convert(converter = MoneyAccountType.JpaConverter.class)
    @Column(name = "type", nullable = false)
    private MoneyAccountType type;

    @Column(name = "bank_name")
    private String bankName;

    @Column(name = "account_no_last4")
    private String accountNoLast4;

    @Column(name = "ifsc")
    private String ifsc;

    @Column(name = "ledger_account_id", nullable = false)
    private Long ledgerAccountId;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

}
