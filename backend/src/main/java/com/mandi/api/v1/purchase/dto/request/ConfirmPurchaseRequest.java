package com.mandi.api.v1.purchase.dto.request;

import java.math.BigDecimal;
import java.util.UUID;

import com.mandi.domain.enums.PaymentMode;

/**
 * @param expectedNetPayable    the net payable the user saw; confirmation stops if the server's differs
 * @param expenseMoneyAccountId firm-paid charges were paid from this cash or bank account; leave out = unpaid
 * @param expensePaymentMode    how they were paid; leave out = CASH for a cash account, else OTHER
 */
public record ConfirmPurchaseRequest(BigDecimal expectedNetPayable, UUID expenseMoneyAccountId,
                                     PaymentMode expensePaymentMode) {
}
