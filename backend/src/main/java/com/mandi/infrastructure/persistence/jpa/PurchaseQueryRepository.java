package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.StockStatus;

/** Reads from {@code purchases}. */
public interface PurchaseQueryRepository extends Repository<Purchase, Long> {

    @Query("""
            select count(p) from Purchase p
            where p.firmId = :firmId and p.status = :status and p.stockStatus <> :received""")
    long countByStockNot(@Param("firmId") Long firmId, @Param("status") DocumentStatus status,
                         @Param("received") StockStatus received);
}
