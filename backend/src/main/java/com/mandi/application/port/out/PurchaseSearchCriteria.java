package com.mandi.application.port.out;

import java.time.LocalDate;

import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.domain.enums.StockStatus;

/**
 * Filters of the purchase register (PRD 19.2); a null filter is not applied. Payment and stock
 * status filters match confirmed purchases only. {@code search} matches the farmer's name, the
 * bill number or the Boli Parchi No., ignoring case.
 *
 * @param page 0-based
 */
public record PurchaseSearchCriteria(LocalDate from, LocalDate to, Long firmMandiId, Long cropId, Long farmerId,
                                     String search, DocumentStatus status, PaymentStatus paymentStatus,
                                     StockStatus stockStatus, int page, int size) {
}
