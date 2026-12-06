package com.mandi.infrastructure.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.OpeningBalanceRepositoryPort;
import com.mandi.domain.entity.opening.OpeningBalanceEntry;
import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.OpeningEntryType;
import com.mandi.domain.enums.RecordStatus;
import com.mandi.infrastructure.persistence.jpa.OpeningBalanceCommandRepository;
import com.mandi.infrastructure.persistence.jpa.OpeningBalanceQueryRepository;

@Component
class OpeningBalanceRepositoryAdapter implements OpeningBalanceRepositoryPort {

    private final OpeningBalanceCommandRepository entries;
    private final OpeningBalanceQueryRepository queries;

    OpeningBalanceRepositoryAdapter(OpeningBalanceCommandRepository entries, OpeningBalanceQueryRepository queries) {
        this.entries = entries;
        this.queries = queries;
    }

    @Override
    public OpeningBalanceEntry save(OpeningBalanceEntry entry) {
        return entries.saveAndFlush(entry);
    }

    @Override
    public List<OpeningBalanceEntry> findAll(long firmId) {
        return queries.findAll(firmId);
    }

    @Override
    public Optional<OpeningBalanceEntry> findForUpdate(long firmId, UUID publicId) {
        return queries.findForUpdate(firmId, publicId);
    }

    @Override
    public boolean hasActiveForMoneyAccount(long firmId, long moneyAccountId) {
        return queries.existsForMoneyAccount(firmId, OpeningEntryType.MONEY_ACCOUNT, RecordStatus.ACTIVE, moneyAccountId);
    }

    @Override
    public boolean hasActiveForStock(long firmId, long godownId, long cropId) {
        return queries.existsForStock(firmId, OpeningEntryType.STOCK, RecordStatus.ACTIVE, godownId, cropId);
    }

    @Override
    public int releaseAllocations(long firmId, long entryId, long userId, Instant at) {
        return entries.releaseAllocations(firmId, entryId, userId, at, AllocationStatus.ACTIVE, AllocationStatus.RELEASED);
    }
}
