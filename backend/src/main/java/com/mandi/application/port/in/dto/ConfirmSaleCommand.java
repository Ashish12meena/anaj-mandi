package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.mandi.domain.enums.PaymentMode;

/**
 * Confirm a saved draft (PRD 14.5).
 *
 * @param expectedNetReceivable the net receivable the user saw; the server's recalculation must agree
 *                              (SALE_TOTAL_CHANGED otherwise)
 * @param expenseMoneyAccountId firm-paid charges were paid from this account; null = unpaid
 * @param expensePaymentMode    how they were paid; null = cash for a cash account, else other
 */
public record ConfirmSaleCommand(Long firmId, Long actorUserId, UUID saleId, BigDecimal expectedNetReceivable,
                                 UUID expenseMoneyAccountId, PaymentMode expensePaymentMode) {
}
