package com.mandi.application.port.out;

import java.time.LocalDate;

import com.mandi.domain.enums.ExpensePaymentStatus;
import com.mandi.domain.enums.RecordStatus;

/**
 * Filters of the expense register (PRD 15, 19.5); a null filter is not applied. {@code search}
 * matches the payee, the description, the voucher number or the related purchase or sale number,
 * ignoring case. {@code moneyAccountId} matches the account an expense was paid from.
 *
 * @param page 0-based
 */
public record ExpenseSearchCriteria(LocalDate from, LocalDate to, Long categoryId, String search, Long moneyAccountId,
                                    ExpensePaymentStatus paymentStatus, RecordStatus status, int page, int size) {
}
