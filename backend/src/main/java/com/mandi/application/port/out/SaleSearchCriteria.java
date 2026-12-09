package com.mandi.application.port.out;

import java.time.LocalDate;

import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;

/**
 * Filters of the sale register (PRD 19.4); a null filter is not applied. The payment status filter
 * matches confirmed sales only. {@code search} matches the client's name or the bill number,
 * ignoring case.
 *
 * @param page 0-based
 */
public record SaleSearchCriteria(LocalDate from, LocalDate to, Long cropId, Long godownId, Long clientId, String search,
                                 DocumentStatus status, PaymentStatus paymentStatus, int page, int size) {
}
