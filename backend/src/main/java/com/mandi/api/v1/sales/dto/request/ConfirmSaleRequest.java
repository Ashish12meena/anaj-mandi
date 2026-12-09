package com.mandi.api.v1.sales.dto.request;

import java.math.BigDecimal;
import java.util.UUID;

import com.mandi.domain.enums.PaymentMode;

/**
 * @param expectedNetReceivable the net receivable the user saw; confirmation stops if the server's differs
 * @param expenseMoneyAccountId firm-paid charges were paid from this cash or bank account; leave out = unpaid
 * @param expensePaymentMode    how they were paid; leave out = CASH for a cash account, else OTHER
 */
public record ConfirmSaleRequest(BigDecimal expectedNetReceivable, UUID expenseMoneyAccountId,
                                 PaymentMode expensePaymentMode) {
}
