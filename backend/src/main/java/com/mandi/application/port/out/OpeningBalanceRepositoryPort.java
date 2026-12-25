package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.opening.OpeningBalanceEntry;

/** Opening balances (db/migration/V1_10__opening.sql). */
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

    /**
     * Active opening balances the firm owed a farmer (amount above zero): bills a farmer payment can
     * settle, oldest first. {@code farmerId} null = every farmer.
     */
    List<OpeningBalanceEntry> findFarmerDues(long firmId, Long farmerId);

    /** {@link #findFarmerDues} for one farmer, locked until the transaction ends (recording a payment). */
    List<OpeningBalanceEntry> lockFarmerDues(long firmId, long farmerId);

    /**
     * Active opening balances a client owed the firm (amount above zero): bills a client receipt can
     * settle, oldest first. {@code clientId} null = every client.
     */
    List<OpeningBalanceEntry> findClientDues(long firmId, Long clientId);

    /** {@link #findClientDues} for one client, locked until the transaction ends (recording a receipt). */
    List<OpeningBalanceEntry> lockClientDues(long firmId, long clientId);

    /** The firm's entries with these ids, in any status. */
    List<OpeningBalanceEntry> findAllById(long firmId, Collection<Long> ids);

    /** The firm's entries with these ids, locked until the transaction ends, in id order. */
    List<OpeningBalanceEntry> lockAllById(long firmId, Collection<Long> ids);

    /** Amount settled by active payment allocations, per entry (missing = nothing). */
    Map<Long, BigDecimal> paidAmounts(long firmId, Collection<Long> entryIds);
}
