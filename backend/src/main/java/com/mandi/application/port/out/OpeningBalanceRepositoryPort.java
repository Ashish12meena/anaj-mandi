package com.mandi.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.opening.OpeningBalanceEntry;

/** Opening balances (sql/v1/10_opening.sql). */
public interface OpeningBalanceRepositoryPort {

    /** Saves and flushes, so the new entry has its id for the journal. */
    OpeningBalanceEntry save(OpeningBalanceEntry entry);

    /** Every entry of the firm, active and cancelled, oldest first. */
    List<OpeningBalanceEntry> findAll(long firmId);

    /** The entry, locked until the transaction ends. */
    Optional<OpeningBalanceEntry> findForUpdate(long firmId, UUID publicId);

    boolean hasActiveForMoneyAccount(long firmId, long moneyAccountId);

    boolean hasActiveForStock(long firmId, long godownId, long cropId);

    /** Releases the payment allocations that settle this entry: those payments become advances again. */
    int releaseAllocations(long firmId, long entryId, long userId, Instant at);
}
