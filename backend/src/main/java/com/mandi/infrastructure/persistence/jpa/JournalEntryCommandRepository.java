package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.ledger.JournalEntry;

/** Writes to {@code journal_entries} and, by cascade, {@code journal_lines}. Append-only. */
public interface JournalEntryCommandRepository extends JpaRepository<JournalEntry, Long> {
}
