package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.domain.enums.StockStatus;

/**
 * Filters of the purchase register (PRD 19.2); null = not filtered.
 *
 * @param search farmer name or bill number, any case
 * @param page   1-based; null = 1
 * @param size   null = 25, at most 100
 */
public record PurchasesQuery(Long firmId, Long actorUserId, LocalDate from, LocalDate to, UUID mandiId, UUID cropId,
                             UUID farmerId, String search, DocumentStatus status, PaymentStatus paymentStatus,
                             StockStatus stockStatus, Integer page, Integer size) {
}
