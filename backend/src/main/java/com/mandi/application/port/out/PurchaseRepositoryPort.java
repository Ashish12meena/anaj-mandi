package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.purchase.StockReceipt;

/** Purchases, their charge lines and stock receipts (db/migration/V1_07__purchase.sql), and what settles them. */
public interface PurchaseRepositoryPort {

    /** Confirmed purchases whose stock is not fully received yet (PRD 11.2). */
    long countAwaitingStock(long firmId);

    /**
     * Kg of a crop bought on confirmed purchases but not received into any godown yet (PRD 11.2):
     * it cannot be sold until it arrives.
     */
    BigDecimal awaitingStockKg(long firmId, long cropId);

    /** Confirmed purchases whose stock is not fully received yet, oldest first (date, then id). */
    List<Purchase> findAwaitingStock(long firmId);

    /** Kg received by active stock receipts, per purchase (missing = nothing received). */
    Map<Long, BigDecimal> receivedKg(long firmId, Collection<Long> purchaseIds);

    /** The firm's stock receipts with these ids. */
    List<StockReceipt> findReceiptsById(long firmId, Collection<Long> ids);

    /** Saves the purchase with its charge lines and flushes, so a database rule fails here. */
    Purchase save(Purchase purchase);

    void delete(Purchase purchase);

    Optional<Purchase> find(long firmId, UUID publicId);

    /** The purchase, locked until the transaction ends: confirm, cancel and draft edits take turns. */
    Optional<Purchase> findForUpdate(long firmId, UUID publicId);

    /** One page of the firm's purchases, newest first. */
    PurchasePage search(long firmId, PurchaseSearchCriteria criteria);

    /**
     * Drafts and confirmed purchases of this mandi dated from..to with this Boli Parchi No. (ignoring case and
     * spaces at the ends), oldest first, at most {@code limit}. Cancelled ones do not count.
     */
    List<Purchase> findSameParchi(long firmId, long firmMandiId, String number, LocalDate from, LocalDate to, int limit);

    StockReceipt saveReceipt(StockReceipt receipt);

    /** The purchase's receipts, active and cancelled, oldest first. */
    List<StockReceipt> findReceipts(long firmId, long purchaseId);

    /** Amount settled by active payment allocations, per purchase (missing = nothing paid). */
    Map<Long, BigDecimal> paidAmounts(long firmId, Collection<Long> purchaseIds);

    /** Amount taken off by approved additional deductions linked to it (PRD 12.6), per purchase (missing = nothing). */
    Map<Long, BigDecimal> deductedAmounts(long firmId, Collection<Long> purchaseIds);

    /**
     * What is settled on each purchase: active payment allocations plus approved deductions linked to it
     * (missing = nothing). The payment status and what is still owed follow this.
     */
    Map<Long, BigDecimal> settledAmounts(long firmId, Collection<Long> purchaseIds);

    /** The payments applied to this purchase (active and released), oldest first. */
    List<AllocationView> findAllocations(long firmId, long purchaseId);

    /** Cancelling the purchase: what was applied to it goes back to the payments as advance (PRD 20.3). */
    int releaseAllocations(long firmId, long purchaseId, long userId, Instant at);

    /**
     * Confirmed purchases with a net payable above zero not yet fully paid, oldest first (date, then
     * id): the bills a farmer payment can settle (PRD 12.3). {@code farmerId} null = every farmer.
     */
    List<Purchase> findUnpaid(long firmId, Long farmerId);

    /** {@link #findUnpaid} for one farmer, locked until the transaction ends (recording a payment). */
    List<Purchase> lockUnpaid(long firmId, long farmerId);

    /** The firm's purchases with these ids, in any status. */
    List<Purchase> findAllById(long firmId, Collection<Long> ids);

    /** The firm's purchases with these ids, locked until the transaction ends, in id order (no deadlock). */
    List<Purchase> lockAllById(long firmId, Collection<Long> ids);
}
