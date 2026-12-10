package com.mandi.application.port.out;

import java.time.LocalDate;

import com.mandi.domain.enums.AdjustmentRequestStatus;

/**
 * A search of additional deductions; null means "any". Dates are request dates.
 *
 * @param search farmer name or reason (contains, ignoring case)
 * @param page   0-based
 */
public record DeductionSearchCriteria(LocalDate from, LocalDate to, Long farmerId, Long purchaseId,
                                      AdjustmentRequestStatus status, String search, int page, int size) {
}
