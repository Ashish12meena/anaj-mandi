package com.mandi.application.port.out;

/** Purchases (sql/v1/07_purchase.sql). Grows with the purchase module. */
public interface PurchaseRepositoryPort {

    /** Confirmed purchases whose stock is not fully received yet (PRD 11.2). */
    long countAwaitingStock(long firmId);
}
