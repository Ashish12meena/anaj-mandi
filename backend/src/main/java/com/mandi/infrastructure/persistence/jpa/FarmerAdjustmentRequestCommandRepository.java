package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.money.FarmerAdjustmentRequest;

/** Writes to {@code farmer_adjustment_requests}. */
public interface FarmerAdjustmentRequestCommandRepository extends JpaRepository<FarmerAdjustmentRequest, Long> {
}
