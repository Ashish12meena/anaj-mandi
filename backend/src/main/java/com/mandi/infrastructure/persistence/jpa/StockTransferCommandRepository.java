package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.stock.StockTransfer;

/** Writes to {@code stock_transfers}. */
public interface StockTransferCommandRepository extends JpaRepository<StockTransfer, Long> {
}
