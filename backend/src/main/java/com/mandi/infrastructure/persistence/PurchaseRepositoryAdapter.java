package com.mandi.infrastructure.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.mandi.application.port.out.AllocationView;
import com.mandi.application.port.out.PurchasePage;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.port.out.PurchaseSearchCriteria;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.purchase.StockReceipt;
import com.mandi.domain.enums.AdjustmentRequestStatus;
import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.domain.enums.RecordStatus;
import com.mandi.domain.enums.StockStatus;
import com.mandi.infrastructure.persistence.jpa.PurchaseCommandRepository;
import com.mandi.infrastructure.persistence.jpa.PurchaseQueryRepository;
import com.mandi.infrastructure.persistence.jpa.StockReceiptCommandRepository;

@Component
class PurchaseRepositoryAdapter implements PurchaseRepositoryPort {

    private final PurchaseCommandRepository purchases;
    private final PurchaseQueryRepository queries;
    private final StockReceiptCommandRepository receipts;

    PurchaseRepositoryAdapter(PurchaseCommandRepository purchases, PurchaseQueryRepository queries,
                              StockReceiptCommandRepository receipts) {
        this.purchases = purchases;
        this.queries = queries;
        this.receipts = receipts;
    }

    @Override
    public long countAwaitingStock(long firmId) {
        return queries.countByStockNot(firmId, DocumentStatus.CONFIRMED, StockStatus.RECEIVED);
    }

    @Override
    public BigDecimal awaitingStockKg(long firmId, long cropId) {
        BigDecimal bought = queries.netWeightAwaitingStock(firmId, cropId, DocumentStatus.CONFIRMED, StockStatus.RECEIVED);
        BigDecimal received = queries.receivedAwaitingStock(firmId, cropId, DocumentStatus.CONFIRMED, StockStatus.RECEIVED,
                RecordStatus.ACTIVE);
        return bought.subtract(received).max(BigDecimal.ZERO);
    }

    @Override
    public List<Purchase> findAwaitingStock(long firmId) {
        return queries.findAwaitingStock(firmId, DocumentStatus.CONFIRMED, StockStatus.RECEIVED);
    }

    @Override
    public Map<Long, BigDecimal> receivedKg(long firmId, Collection<Long> purchaseIds) {
        Map<Long, BigDecimal> received = new HashMap<>();
        if (purchaseIds.isEmpty()) {
            return received;
        }
        for (Object[] row : queries.receivedKg(firmId, purchaseIds, RecordStatus.ACTIVE)) {
            received.put((Long) row[0], (BigDecimal) row[1]);
        }
        return received;
    }

    @Override
    public List<StockReceipt> findReceiptsById(long firmId, Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : queries.findReceiptsById(firmId, ids);
    }

    @Override
    public Purchase save(Purchase purchase) {
        Objects.requireNonNull(purchase.getFirmId(), "firmId");
        return purchases.saveAndFlush(purchase);
    }

    @Override
    public void delete(Purchase purchase) {
        purchases.delete(purchase);
        purchases.flush();
    }

    @Override
    public Optional<Purchase> find(long firmId, UUID publicId) {
        return queries.findByPublicId(firmId, publicId);
    }

    @Override
    public Optional<Purchase> findForUpdate(long firmId, UUID publicId) {
        return queries.findByPublicIdForUpdate(firmId, publicId);
    }

    @Override
    public PurchasePage search(long firmId, PurchaseSearchCriteria c) {
        String search = c.search() == null || c.search().isBlank() ? null
                : "%" + c.search().strip().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        Page<Purchase> page = queries.search(firmId, c.from(), c.to(), c.firmMandiId(), c.cropId(), c.farmerId(), c.status(),
                c.paymentStatus(), c.stockStatus(), DocumentStatus.CONFIRMED, search, PageRequest.of(c.page(), c.size()));
        return new PurchasePage(page.getContent(), page.getTotalElements());
    }

    @Override
    public List<Purchase> findSameParchi(long firmId, long firmMandiId, String number, LocalDate from, LocalDate to, int limit) {
        return queries.findSameParchi(firmId, firmMandiId, number.strip().toLowerCase(Locale.ROOT), from, to,
                DocumentStatus.CANCELLED, PageRequest.of(0, limit));
    }

    @Override
    public StockReceipt saveReceipt(StockReceipt receipt) {
        Objects.requireNonNull(receipt.getFirmId(), "firmId");
        return receipts.saveAndFlush(receipt);
    }

    @Override
    public List<StockReceipt> findReceipts(long firmId, long purchaseId) {
        return queries.findReceipts(firmId, purchaseId);
    }

    @Override
    public Map<Long, BigDecimal> paidAmounts(long firmId, Collection<Long> purchaseIds) {
        Map<Long, BigDecimal> paid = new HashMap<>();
        if (purchaseIds.isEmpty()) {
            return paid;
        }
        for (Object[] row : queries.paidAmounts(firmId, purchaseIds, AllocationStatus.ACTIVE)) {
            paid.put((Long) row[0], (BigDecimal) row[1]);
        }
        return paid;
    }

    @Override
    public Map<Long, BigDecimal> deductedAmounts(long firmId, Collection<Long> purchaseIds) {
        Map<Long, BigDecimal> deducted = new HashMap<>();
        if (purchaseIds.isEmpty()) {
            return deducted;
        }
        for (Object[] row : queries.deductedAmounts(firmId, purchaseIds, AdjustmentRequestStatus.APPROVED)) {
            deducted.put((Long) row[0], (BigDecimal) row[1]);
        }
        return deducted;
    }

    @Override
    public Map<Long, BigDecimal> settledAmounts(long firmId, Collection<Long> purchaseIds) {
        Map<Long, BigDecimal> settled = paidAmounts(firmId, purchaseIds);
        deductedAmounts(firmId, purchaseIds).forEach((id, amount) -> settled.merge(id, amount, BigDecimal::add));
        return settled;
    }

    @Override
    public List<AllocationView> findAllocations(long firmId, long purchaseId) {
        return queries.findAllocations(firmId, purchaseId);
    }

    @Override
    public int releaseAllocations(long firmId, long purchaseId, long userId, Instant at) {
        return purchases.releaseAllocations(firmId, purchaseId, userId, at, AllocationStatus.ACTIVE, AllocationStatus.RELEASED);
    }

    @Override
    public List<Purchase> findUnpaid(long firmId, Long farmerId) {
        return queries.findUnpaid(firmId, farmerId, DocumentStatus.CONFIRMED, PaymentStatus.PAID);
    }

    @Override
    public List<Purchase> lockUnpaid(long firmId, long farmerId) {
        return queries.lockUnpaid(firmId, farmerId, DocumentStatus.CONFIRMED, PaymentStatus.PAID);
    }

    @Override
    public List<Purchase> findAllById(long firmId, Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : queries.findAllById(firmId, ids);
    }

    @Override
    public List<Purchase> lockAllById(long firmId, Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : queries.lockAllById(firmId, ids);
    }
}
