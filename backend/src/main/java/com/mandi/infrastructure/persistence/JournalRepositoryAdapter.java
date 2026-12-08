package com.mandi.infrastructure.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.JournalRepositoryPort;
import com.mandi.application.port.out.PartyLedgerLine;
import com.mandi.domain.entity.ledger.JournalEntry;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.infrastructure.persistence.jpa.JournalEntryCommandRepository;
import com.mandi.infrastructure.persistence.jpa.JournalQueryRepository;

@Component
class JournalRepositoryAdapter implements JournalRepositoryPort {

    private final JournalEntryCommandRepository entries;
    private final JournalQueryRepository queries;

    JournalRepositoryAdapter(JournalEntryCommandRepository entries, JournalQueryRepository queries) {
        this.entries = entries;
        this.queries = queries;
    }

    @Override
    public JournalEntry saveEntry(JournalEntry entry) {
        return entries.saveAndFlush(entry);
    }

    @Override
    public Optional<JournalEntry> findPosting(long firmId, JournalSourceType sourceType, long sourceId) {
        return queries.findPosting(firmId, sourceType, sourceId);
    }

    @Override
    public List<PartyLedgerLine> findPartyLines(long firmId, long partyId) {
        return queries.findPartyLines(firmId, partyId);
    }
}
