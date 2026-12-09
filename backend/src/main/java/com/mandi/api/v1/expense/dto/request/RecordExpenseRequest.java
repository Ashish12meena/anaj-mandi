package com.mandi.api.v1.expense.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Size;

import com.mandi.domain.enums.PaymentMode;

/**
 * A new expense (PRD 15.1). The amount as a string, e.g. "1200.00".
 *
 * @param paidNow    true: paid on the expense date from {@code moneyAccountId} by {@code mode}; false: unpaid
 * @param purchaseId optional, a confirmed purchase (not with {@code saleId})
 * @param saleId     optional, a confirmed sale
 */
public record RecordExpenseRequest(LocalDate expenseDate, UUID categoryId, BigDecimal amount,
                                   @Size(max = 500) String payeeName, Boolean paidNow, UUID moneyAccountId,
                                   PaymentMode mode, @Size(max = 500) String reference, UUID purchaseId, UUID saleId,
                                   UUID godownId, @Size(max = 2000) String description) {
}
