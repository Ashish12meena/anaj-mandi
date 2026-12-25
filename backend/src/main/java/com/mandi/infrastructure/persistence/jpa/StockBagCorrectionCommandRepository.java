package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.stock.StockBagCorrection;

/** Writes to {@code stock_bag_corrections}. */
public interface StockBagCorrectionCommandRepository extends JpaRepository<StockBagCorrection, Long> {
}
