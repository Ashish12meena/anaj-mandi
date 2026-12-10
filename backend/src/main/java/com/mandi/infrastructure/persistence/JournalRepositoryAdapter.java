package com.mandi.infrastructure.persistence;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.JournalRepositoryPort;
import com.mandi.application.port.out.AccountLedgerLine;
import com.mandi.application.port.out.PartyLedgerLine;
import com.mandi.domain.entity.ledger.JournalEntry;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.infrastructure.persistence.jpa.JournalEntryCommandRepository;
import com.mandi.infrastructure.persistence.jpa.JournalQueryRepository;

@Component
class JournalRepositoryAdapter implements JournalRepositoryPort {

    private static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1);
    private static final LocalDate LATEST = LocalDate.of(9999, 12, 31);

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

    @Override
    public List<AccountLedgerLine> findAccountLines(long firmId, long ledgerAccountId, LocalDate from, LocalDate to) {
        return queries.findAccountLines(firmId, ledgerAccountId, from == null ? EARLIEST : from, to == null ? LATEST : to);
    }

    @Override
    public BigDecimal accountBalanceBefore(long firmId, long ledgerAccountId, LocalDate date) {
        BigDecimal sum = queries.accountBalanceBefore(firmId, ledgerAccountId, date);
        return sum == null ? BigDecimal.ZERO : sum;
    }
}
