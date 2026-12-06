package com.mandi.infrastructure.persistence.jpa;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.period.FinancialYearClosure;
import com.mandi.domain.entity.period.LockEvent;
import com.mandi.domain.enums.AdjustmentRequestStatus;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.StockStatus;

/** Reads of {@code lock_events}, {@code financial_year_closures} and a period's open items. */
public interface PeriodQueryRepository extends Repository<LockEvent, Long> {

    @Query("select e from LockEvent e where e.firmId = :firmId order by e.at desc, e.id desc")
    List<LockEvent> findEvents(@Param("firmId") Long firmId);

    @Query("select c from FinancialYearClosure c where c.firmId = :firmId order by c.financialYear")
    List<FinancialYearClosure> findClosures(@Param("firmId") Long firmId);

    @Query("""
            select count(p) from Purchase p
            where p.firmId = :firmId and p.status = :status and p.purchaseDate between :from and :to""")
    long countPurchases(@Param("firmId") Long firmId, @Param("status") DocumentStatus status,
                        @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select count(s) from Sale s
            where s.firmId = :firmId and s.status = :status and s.saleDate between :from and :to""")
    long countSales(@Param("firmId") Long firmId, @Param("status") DocumentStatus status,
                    @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select count(r) from FarmerAdjustmentRequest r
            where r.firmId = :firmId and r.status = :status and r.requestDate between :from and :to""")
    long countAdjustmentRequests(@Param("firmId") Long firmId, @Param("status") AdjustmentRequestStatus status,
                                 @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select count(p) from Purchase p
            where p.firmId = :firmId and p.status = :status and p.stockStatus <> :received
              and p.purchaseDate between :from and :to""")
    long countPurchasesAwaitingStock(@Param("firmId") Long firmId, @Param("status") DocumentStatus status,
                                     @Param("received") StockStatus received,
                                     @Param("from") LocalDate from, @Param("to") LocalDate to);
}
