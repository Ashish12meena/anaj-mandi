package com.mandi.infrastructure.persistence.jpa;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.enums.AllocationStatus;

/** Writes to {@code sales} (with their charge lines), and releases the allocations that settle one. */
public interface SaleCommandRepository extends JpaRepository<Sale, Long> {

    @Modifying(flushAutomatically = true)
    @Query("""
            update PaymentAllocation a set a.status = :released, a.releasedBy = :userId, a.releasedAt = :at,
                   a.updatedBy = :userId, a.updatedAt = :at
            where a.firmId = :firmId and a.saleId = :saleId and a.status = :active""")
    int releaseAllocations(@Param("firmId") Long firmId, @Param("saleId") Long saleId, @Param("userId") Long userId,
                           @Param("at") Instant at, @Param("active") AllocationStatus active,
                           @Param("released") AllocationStatus released);
}
