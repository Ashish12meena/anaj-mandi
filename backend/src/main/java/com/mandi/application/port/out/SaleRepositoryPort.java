package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.sales.Sale;

/** Sales and their charge lines (db/migration/V1_08__sales.sql), and the client receipts that settle them. */
public interface SaleRepositoryPort {

    /** Saves the sale with its charge lines and flushes, so a database rule fails here. */
    Sale save(Sale sale);

    void delete(Sale sale);

    Optional<Sale> find(long firmId, UUID publicId);

    /** The sale, locked until the transaction ends: confirm, cancel and draft edits take turns. */
    Optional<Sale> findForUpdate(long firmId, UUID publicId);

    /** One page of the firm's sales, newest first. */
    SalePage search(long firmId, SaleSearchCriteria criteria);

    /** Amount settled by active receipt allocations, per sale (missing = nothing received). */
    Map<Long, BigDecimal> paidAmounts(long firmId, Collection<Long> saleIds);

    /** The receipts applied to this sale (active and released), oldest first. */
    List<AllocationView> findAllocations(long firmId, long saleId);

    /** Cancelling the sale: what was applied to it goes back to the receipts as client advance (PRD 20.3). */
    int releaseAllocations(long firmId, long saleId, long userId, Instant at);

    /**
     * Confirmed sales not yet fully received, with a net receivable above zero: bills a client receipt
     * can settle, oldest first. {@code clientId} null = every client.
     */
    List<Sale> findUnpaid(long firmId, Long clientId);

    /** {@link #findUnpaid} for one client, locked until the transaction ends (recording a receipt). */
    List<Sale> lockUnpaid(long firmId, long clientId);

    /** The firm's sales with these ids, in any status. */
    List<Sale> findAllById(long firmId, Collection<Long> ids);

    /** The firm's sales with these ids, locked until the transaction ends, in id order. */
    List<Sale> lockAllById(long firmId, Collection<Long> ids);
}
