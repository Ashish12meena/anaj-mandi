package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.stock.StockAdjustment;

/** Writes to {@code stock_adjustments}. */
public interface StockAdjustmentCommandRepository extends JpaRepository<StockAdjustment, Long> {
}
