package com.mandi.infrastructure.persistence.jpa;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.enums.AllocationStatus;

/** Writes to {@code payments}, and releases a payment's allocations. */
public interface PaymentCommandRepository extends JpaRepository<Payment, Long> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update PaymentAllocation a set a.status = :released, a.releasedBy = :userId, a.releasedAt = :at,
                   a.updatedBy = :userId, a.updatedAt = :at
            where a.firmId = :firmId and a.paymentId = :paymentId and a.status = :active""")
    int releaseAllocations(@Param("firmId") Long firmId, @Param("paymentId") Long paymentId, @Param("userId") Long userId,
                           @Param("at") Instant at, @Param("active") AllocationStatus active,
                           @Param("released") AllocationStatus released);
}
