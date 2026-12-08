package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.money.Payment;

/** Writes to {@code payments}. */
public interface PaymentCommandRepository extends JpaRepository<Payment, Long> {
}
