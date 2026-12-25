package com.mandi.domain.entity.ledger;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.mandi.domain.entity.base.BaseEntity;
import com.mandi.domain.enums.JournalSourceType;

/**
 * One accounting entry. Append-only; total debit = total credit (Data Model 8.2).
 *
 * <p>Table {@code journal_entries} - db/migration/V1_05__ledger.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "journal_entries")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class JournalEntry extends BaseEntity {

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(name = "financial_year", nullable = false)
    private String financialYear;

    @Convert(converter = JournalSourceType.JpaConverter.class)
    @Column(name = "source_type", nullable = false)
    private JournalSourceType sourceType;

    @Column(name = "source_id", nullable = false)
    private Long sourceId;

    @Column(name = "narration")
    private String narration;

    @Column(name = "reverses_entry_id")
    private Long reversesEntryId;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "journalEntry", cascade = CascadeType.PERSIST, orphanRemoval = false)
    @OrderBy("id")
    private List<JournalLine> lines = new ArrayList<>();

    public void addLine(JournalLine line) {
        lines.add(line);
        line.setJournalEntry(this);
    }

    @PrePersist
    protected void onCreateJournalEntry() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
    }
}
