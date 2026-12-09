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

import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.money.PaymentAllocation;
import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.RecordStatus;

/** Reads from {@code expenses}, {@code payments} and {@code payment_allocations}. */
public interface MoneyQueryRepository extends Repository<Expense, Long> {

    @Query("select e from Expense e where e.firmId = :firmId and e.purchaseId = :purchaseId order by e.id")
    List<Expense> findByPurchase(@Param("firmId") Long firmId, @Param("purchaseId") Long purchaseId);

    @Query("select e from Expense e where e.firmId = :firmId and e.saleId = :saleId order by e.id")
    List<Expense> findBySale(@Param("firmId") Long firmId, @Param("saleId") Long saleId);

    @Query("select p from Payment p where p.firmId = :firmId and p.id in :ids")
    List<Payment> findPayments(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p from Payment p
            where p.firmId = :firmId and p.partyId = :partyId and p.kind = :kind and p.status = :active
            order by p.paymentDate, p.id""")
    List<Payment> lockPartyPayments(@Param("firmId") Long firmId, @Param("partyId") Long partyId,
                                    @Param("kind") PaymentKind kind, @Param("active") RecordStatus active);

    @Query("""
            select a.paymentId, sum(a.amount) from PaymentAllocation a
            where a.firmId = :firmId and a.paymentId in :ids and a.status = :active
            group by a.paymentId""")
    List<Object[]> allocatedAmounts(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids,
                                    @Param("active") AllocationStatus active);

    @Query("select p from Payment p where p.firmId = :firmId and p.kind = :kind and p.publicId = :publicId")
    Optional<Payment> findPayment(@Param("firmId") Long firmId, @Param("kind") PaymentKind kind,
                                  @Param("publicId") UUID publicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.firmId = :firmId and p.kind = :kind and p.publicId = :publicId")
    Optional<Payment> lockPayment(@Param("firmId") Long firmId, @Param("kind") PaymentKind kind,
                                  @Param("publicId") UUID publicId);

    /** A payment register, newest first, then by id so rows never swap between pages. */
    @Query(value = """
            select p from Payment p left join Party f on f.id = p.partyId and f.firmId = p.firmId
            where p.firmId = :firmId and p.kind = :kind
              and (:from is null or p.paymentDate >= :from)
              and (:to is null or p.paymentDate <= :to)
              and (:partyId is null or p.partyId = :partyId)
              and (:accountId is null or p.moneyAccountId = :accountId)
              and (:mode is null or p.mode = :mode)
              and (:status is null or p.status = :status)
              and (:search is null or lower(f.name) like :search or lower(p.voucherNo) like :search)
            order by p.paymentDate desc, p.id desc""",
            countQuery = """
            select count(p) from Payment p left join Party f on f.id = p.partyId and f.firmId = p.firmId
            where p.firmId = :firmId and p.kind = :kind
              and (:from is null or p.paymentDate >= :from)
              and (:to is null or p.paymentDate <= :to)
              and (:partyId is null or p.partyId = :partyId)
              and (:accountId is null or p.moneyAccountId = :accountId)
              and (:mode is null or p.mode = :mode)
              and (:status is null or p.status = :status)
              and (:search is null or lower(f.name) like :search or lower(p.voucherNo) like :search)""")
    Page<Payment> searchPayments(@Param("firmId") Long firmId, @Param("kind") PaymentKind kind,
                                 @Param("from") LocalDate from, @Param("to") LocalDate to,
                                 @Param("partyId") Long partyId, @Param("accountId") Long accountId,
                                 @Param("mode") PaymentMode mode, @Param("status") RecordStatus status,
                                 @Param("search") String search, Pageable page);

    @Query("""
            select sum(p.amount) from Payment p left join Party f on f.id = p.partyId and f.firmId = p.firmId
            where p.firmId = :firmId and p.kind = :kind
              and (:from is null or p.paymentDate >= :from)
              and (:to is null or p.paymentDate <= :to)
              and (:partyId is null or p.partyId = :partyId)
              and (:accountId is null or p.moneyAccountId = :accountId)
              and (:mode is null or p.mode = :mode)
              and (:status is null or p.status = :status)
              and (:search is null or lower(f.name) like :search or lower(p.voucherNo) like :search)
              and p.status = :active""")
    BigDecimal sumPayments(@Param("firmId") Long firmId, @Param("kind") PaymentKind kind,
                           @Param("from") LocalDate from, @Param("to") LocalDate to,
                           @Param("partyId") Long partyId, @Param("accountId") Long accountId,
                           @Param("mode") PaymentMode mode, @Param("status") RecordStatus status,
                           @Param("search") String search, @Param("active") RecordStatus active);

    @Query("select a from PaymentAllocation a where a.firmId = :firmId and a.paymentId in :ids order by a.id")
    List<PaymentAllocation> findAllocations(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);
}
