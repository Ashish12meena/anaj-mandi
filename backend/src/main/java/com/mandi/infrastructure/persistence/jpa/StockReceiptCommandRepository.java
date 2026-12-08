package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.purchase.StockReceipt;

/** Writes to {@code stock_receipts}. */
public interface StockReceiptCommandRepository extends JpaRepository<StockReceipt, Long> {
}
