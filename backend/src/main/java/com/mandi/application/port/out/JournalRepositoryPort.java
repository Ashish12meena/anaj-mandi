package com.mandi.application.port.out;

import java.util.List;
import java.util.Optional;

import com.mandi.domain.entity.ledger.JournalEntry;
import com.mandi.domain.enums.JournalSourceType;

/** Journal entries and their lines (sql/v1/05_ledger.sql). Append-only; only JournalPoster writes. */
public interface JournalRepositoryPort {

    /** Saves the entry with its lines and flushes. */
    JournalEntry saveEntry(JournalEntry entry);

    /** The entry a record posted (not a reversal), with its lines. */
    Optional<JournalEntry> findPosting(long firmId, JournalSourceType sourceType, long sourceId);

    /** Every line carrying this party, oldest first (entry date, then entry id). */
    List<PartyLedgerLine> findPartyLines(long firmId, long partyId);
}
