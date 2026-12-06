package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.stock.StockMovement;

/** Writes to {@code stock_movements}. Append-only. */
public interface StockMovementCommandRepository extends JpaRepository<StockMovement, Long> {
}
