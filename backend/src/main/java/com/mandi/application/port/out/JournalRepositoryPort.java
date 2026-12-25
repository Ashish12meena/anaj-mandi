package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.mandi.domain.entity.ledger.JournalEntry;
import com.mandi.domain.enums.JournalSourceType;

/** Journal entries and their lines (db/migration/V1_05__ledger.sql). Append-only; only JournalPoster writes. */
public interface JournalRepositoryPort {

    /** Saves the entry with its lines and flushes. */
    JournalEntry saveEntry(JournalEntry entry);

    /** The entry a record posted (not a reversal), with its lines. */
    Optional<JournalEntry> findPosting(long firmId, JournalSourceType sourceType, long sourceId);

    /** Every line carrying this party, oldest first (entry date, then entry id). */
    List<PartyLedgerLine> findPartyLines(long firmId, long partyId);

    /** Every line on this ledger account dated from {@code from} to {@code to} (either may be null), oldest first (entry date, then entry id). */
    List<AccountLedgerLine> findAccountLines(long firmId, long ledgerAccountId, LocalDate from, LocalDate to);

    /** Debits minus credits on this ledger account dated before {@code date}. */
    BigDecimal accountBalanceBefore(long firmId, long ledgerAccountId, LocalDate date);
}
