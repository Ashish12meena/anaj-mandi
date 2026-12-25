package com.mandi.infrastructure.persistence.jpa;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.application.port.out.AllocationView;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.purchase.StockReceipt;
import com.mandi.domain.enums.AdjustmentRequestStatus;
import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.domain.enums.RecordStatus;
import com.mandi.domain.enums.StockStatus;

/** Reads from {@code purchases}, {@code stock_receipts} and the payment allocations that settle purchases. */
public interface PurchaseQueryRepository extends Repository<Purchase, Long> {

    @Query("""
            select count(p) from Purchase p
            where p.firmId = :firmId and p.status = :status and p.stockStatus <> :received""")
    long countByStockNot(@Param("firmId") Long firmId, @Param("status") DocumentStatus status,
                         @Param("received") StockStatus received);

    @Query("""
            select coalesce(sum(p.netWeightKg), 0) from Purchase p
            where p.firmId = :firmId and p.cropId = :cropId and p.status = :confirmed and p.stockStatus <> :received""")
    BigDecimal netWeightAwaitingStock(@Param("firmId") Long firmId, @Param("cropId") Long cropId,
                                      @Param("confirmed") DocumentStatus confirmed, @Param("received") StockStatus received);

    @Query("""
            select coalesce(sum(r.quantityKg), 0) from StockReceipt r join Purchase p on p.id = r.purchaseId and p.firmId = r.firmId
            where p.firmId = :firmId and p.cropId = :cropId and p.status = :confirmed and p.stockStatus <> :received
              and r.status = :active""")
    BigDecimal receivedAwaitingStock(@Param("firmId") Long firmId, @Param("cropId") Long cropId,
                                     @Param("confirmed") DocumentStatus confirmed, @Param("received") StockStatus received,
                                     @Param("active") RecordStatus active);

    @Query("select p from Purchase p where p.firmId = :firmId and p.publicId = :publicId")
    Optional<Purchase> findByPublicId(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Purchase p where p.firmId = :firmId and p.publicId = :publicId")
    Optional<Purchase> findByPublicIdForUpdate(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    /**
     * The purchase register. Payment and stock status filters match confirmed purchases only; the
     * search matches the farmer's name, the bill number or the Boli Parchi No. Newest first, then by id, so rows never
     * swap between pages.
     */
    @Query(value = """
            select p from Purchase p left join Party f on f.id = p.farmerId and f.firmId = p.firmId
            where p.firmId = :firmId
              and (cast(:from as LocalDate) is null or p.purchaseDate >= :from)
              and (cast(:to as LocalDate) is null or p.purchaseDate <= :to)
              and (:firmMandiId is null or p.firmMandiId = :firmMandiId)
              and (:cropId is null or p.cropId = :cropId)
              and (:farmerId is null or p.farmerId = :farmerId)
              and (:status is null or p.status = :status)
              and (:paymentStatus is null or (p.status = :confirmed and p.paymentStatus = :paymentStatus))
              and (:stockStatus is null or (p.status = :confirmed and p.stockStatus = :stockStatus))
              and (:search is null or lower(f.name) like :search or lower(p.purchaseNo) like :search
                   or lower(p.lotRef) like :search)
            order by p.purchaseDate desc, p.id desc""",
            countQuery = """
            select count(p) from Purchase p left join Party f on f.id = p.farmerId and f.firmId = p.firmId
            where p.firmId = :firmId
              and (cast(:from as LocalDate) is null or p.purchaseDate >= :from)
              and (cast(:to as LocalDate) is null or p.purchaseDate <= :to)
              and (:firmMandiId is null or p.firmMandiId = :firmMandiId)
              and (:cropId is null or p.cropId = :cropId)
              and (:farmerId is null or p.farmerId = :farmerId)
              and (:status is null or p.status = :status)
              and (:paymentStatus is null or (p.status = :confirmed and p.paymentStatus = :paymentStatus))
              and (:stockStatus is null or (p.status = :confirmed and p.stockStatus = :stockStatus))
              and (:search is null or lower(f.name) like :search or lower(p.purchaseNo) like :search
                   or lower(p.lotRef) like :search)""")
    Page<Purchase> search(@Param("firmId") Long firmId, @Param("from") LocalDate from, @Param("to") LocalDate to,
                          @Param("firmMandiId") Long firmMandiId, @Param("cropId") Long cropId,
                          @Param("farmerId") Long farmerId, @Param("status") DocumentStatus status,
                          @Param("paymentStatus") PaymentStatus paymentStatus, @Param("stockStatus") StockStatus stockStatus,
                          @Param("confirmed") DocumentStatus confirmed, @Param("search") String search, Pageable page);

    @Query("""
            select p from Purchase p
            where p.firmId = :firmId and p.firmMandiId = :firmMandiId and p.status <> :cancelled
              and p.purchaseDate between :from and :to and lower(trim(p.lotRef)) = :number
            order by p.purchaseDate, p.id""")
    List<Purchase> findSameParchi(@Param("firmId") Long firmId, @Param("firmMandiId") Long firmMandiId,
                                  @Param("number") String number, @Param("from") LocalDate from, @Param("to") LocalDate to,
                                  @Param("cancelled") DocumentStatus cancelled, Pageable page);

    @Query("select r from StockReceipt r where r.firmId = :firmId and r.purchaseId = :purchaseId order by r.receiptDate, r.id")
    List<StockReceipt> findReceipts(@Param("firmId") Long firmId, @Param("purchaseId") Long purchaseId);

    @Query("""
            select p from Purchase p
            where p.firmId = :firmId and p.status = :confirmed and p.stockStatus <> :received
            order by p.purchaseDate, p.id""")
    List<Purchase> findAwaitingStock(@Param("firmId") Long firmId, @Param("confirmed") DocumentStatus confirmed,
                                     @Param("received") StockStatus received);

    @Query("""
            select r.purchaseId, sum(r.quantityKg) from StockReceipt r
            where r.firmId = :firmId and r.purchaseId in :ids and r.status = :active
            group by r.purchaseId""")
    List<Object[]> receivedKg(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids,
                              @Param("active") RecordStatus active);

    @Query("select r from StockReceipt r where r.firmId = :firmId and r.id in :ids")
    List<StockReceipt> findReceiptsById(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Query("""
            select a.purchaseId, sum(a.amount) from PaymentAllocation a
            where a.firmId = :firmId and a.purchaseId in :ids and a.status = :active
            group by a.purchaseId""")
    List<Object[]> paidAmounts(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids,
                               @Param("active") AllocationStatus active);

    @Query("""
            select r.purchaseId, sum(r.amount) from FarmerAdjustmentRequest r
            where r.firmId = :firmId and r.purchaseId in :ids and r.status = :approved
            group by r.purchaseId""")
    List<Object[]> deductedAmounts(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids,
                                   @Param("approved") AdjustmentRequestStatus approved);

    @Query("""
            select new com.mandi.application.port.out.AllocationView(p.publicId, p.voucherNo, p.paymentDate, a.amount, a.status)
            from PaymentAllocation a join Payment p on p.id = a.paymentId and p.firmId = a.firmId
            where a.firmId = :firmId and a.purchaseId = :purchaseId
            order by p.paymentDate, a.id""")
    List<AllocationView> findAllocations(@Param("firmId") Long firmId, @Param("purchaseId") Long purchaseId);

    @Query("""
            select p from Purchase p
            where p.firmId = :firmId and (:farmerId is null or p.farmerId = :farmerId)
              and p.status = :confirmed and p.paymentStatus <> :paid and p.netPayable > 0
            order by p.purchaseDate, p.id""")
    List<Purchase> findUnpaid(@Param("firmId") Long firmId, @Param("farmerId") Long farmerId,
                              @Param("confirmed") DocumentStatus confirmed, @Param("paid") PaymentStatus paid);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p from Purchase p
            where p.firmId = :firmId and p.farmerId = :farmerId
              and p.status = :confirmed and p.paymentStatus <> :paid and p.netPayable > 0
            order by p.id""")
    List<Purchase> lockUnpaid(@Param("firmId") Long firmId, @Param("farmerId") Long farmerId,
                              @Param("confirmed") DocumentStatus confirmed, @Param("paid") PaymentStatus paid);

    @Query("select p from Purchase p where p.firmId = :firmId and p.id in :ids")
    List<Purchase> findAllById(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Purchase p where p.firmId = :firmId and p.id in :ids order by p.id")
    List<Purchase> lockAllById(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);
}
