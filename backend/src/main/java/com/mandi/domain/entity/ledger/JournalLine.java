package com.mandi.domain.entity.ledger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.Instant;

import com.mandi.domain.entity.base.BaseEntity;

/**
 * One debit or credit line of a journal entry. Append-only.
 *
 * <p>Table {@code journal_lines} - db/migration/V1_05__ledger.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "journal_lines")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class JournalLine extends BaseEntity {

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "journal_entry_id", nullable = false)
    private JournalEntry journalEntry;

    @Column(name = "ledger_account_id", nullable = false)
    private Long ledgerAccountId;

    @Column(name = "party_id")
    private Long partyId;

    @Column(name = "debit", nullable = false, precision = 14, scale = 2)
    private BigDecimal debit = BigDecimal.ZERO;

    @Column(name = "credit", nullable = false, precision = 14, scale = 2)
    private BigDecimal credit = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreateJournalLine() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
    }
}
