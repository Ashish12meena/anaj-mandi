package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.money.PaymentAllocation;

/** Writes to {@code payment_allocations}. */
public interface PaymentAllocationCommandRepository extends JpaRepository<PaymentAllocation, Long> {
}
