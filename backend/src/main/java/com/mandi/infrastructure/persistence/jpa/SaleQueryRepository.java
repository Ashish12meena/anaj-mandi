package com.mandi.infrastructure.persistence.jpa;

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
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;

/** Reads from {@code sales} and the receipt allocations that settle sales. */
public interface SaleQueryRepository extends Repository<Sale, Long> {

    @Query("select s from Sale s where s.firmId = :firmId and s.publicId = :publicId")
    Optional<Sale> findByPublicId(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sale s where s.firmId = :firmId and s.publicId = :publicId")
    Optional<Sale> findByPublicIdForUpdate(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    /**
     * The sale register. The payment status filter matches confirmed sales only; the search
     * matches the client's name or the bill number. Newest first, then by id, so rows never swap
     * between pages.
     */
    @Query(value = """
            select s from Sale s left join Party c on c.id = s.clientId and c.firmId = s.firmId
            where s.firmId = :firmId
              and (cast(:from as LocalDate) is null or s.saleDate >= :from)
              and (cast(:to as LocalDate) is null or s.saleDate <= :to)
              and (:cropId is null or s.cropId = :cropId)
              and (:godownId is null or s.godownId = :godownId)
              and (:clientId is null or s.clientId = :clientId)
              and (:status is null or s.status = :status)
              and (:paymentStatus is null or (s.status = :confirmed and s.paymentStatus = :paymentStatus))
              and (:search is null or lower(c.name) like :search or lower(s.saleNo) like :search)
            order by s.saleDate desc, s.id desc""",
            countQuery = """
            select count(s) from Sale s left join Party c on c.id = s.clientId and c.firmId = s.firmId
            where s.firmId = :firmId
              and (cast(:from as LocalDate) is null or s.saleDate >= :from)
              and (cast(:to as LocalDate) is null or s.saleDate <= :to)
              and (:cropId is null or s.cropId = :cropId)
              and (:godownId is null or s.godownId = :godownId)
              and (:clientId is null or s.clientId = :clientId)
              and (:status is null or s.status = :status)
              and (:paymentStatus is null or (s.status = :confirmed and s.paymentStatus = :paymentStatus))
              and (:search is null or lower(c.name) like :search or lower(s.saleNo) like :search)""")
    Page<Sale> search(@Param("firmId") Long firmId, @Param("from") LocalDate from, @Param("to") LocalDate to,
                      @Param("cropId") Long cropId, @Param("godownId") Long godownId, @Param("clientId") Long clientId,
                      @Param("status") DocumentStatus status, @Param("paymentStatus") PaymentStatus paymentStatus,
                      @Param("confirmed") DocumentStatus confirmed, @Param("search") String search, Pageable page);

    @Query("""
            select a.saleId, sum(a.amount) from PaymentAllocation a
            where a.firmId = :firmId and a.saleId in :ids and a.status = :active
            group by a.saleId""")
    List<Object[]> paidAmounts(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids,
                               @Param("active") AllocationStatus active);

    @Query("""
            select new com.mandi.application.port.out.AllocationView(p.publicId, p.voucherNo, p.paymentDate, a.amount, a.status)
            from PaymentAllocation a join Payment p on p.id = a.paymentId and p.firmId = a.firmId
            where a.firmId = :firmId and a.saleId = :saleId
            order by p.paymentDate, a.id""")
    List<AllocationView> findAllocations(@Param("firmId") Long firmId, @Param("saleId") Long saleId);

    @Query("""
            select s from Sale s
            where s.firmId = :firmId and (:clientId is null or s.clientId = :clientId)
              and s.status = :confirmed and s.paymentStatus <> :paid and s.netReceivable > 0
            order by s.saleDate, s.id""")
    List<Sale> findUnpaid(@Param("firmId") Long firmId, @Param("clientId") Long clientId,
                          @Param("confirmed") DocumentStatus confirmed, @Param("paid") PaymentStatus paid);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from Sale s
            where s.firmId = :firmId and s.clientId = :clientId
              and s.status = :confirmed and s.paymentStatus <> :paid and s.netReceivable > 0
            order by s.id""")
    List<Sale> lockUnpaid(@Param("firmId") Long firmId, @Param("clientId") Long clientId,
                          @Param("confirmed") DocumentStatus confirmed, @Param("paid") PaymentStatus paid);

    @Query("select s from Sale s where s.firmId = :firmId and s.id in :ids")
    List<Sale> findAllById(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sale s where s.firmId = :firmId and s.id in :ids order by s.id")
    List<Sale> lockAllById(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);
}
