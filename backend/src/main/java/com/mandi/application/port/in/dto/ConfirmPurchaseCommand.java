package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.mandi.domain.enums.PaymentMode;

/**
 * Confirm a saved draft (PRD 9.8).
 *
 * @param expectedNetPayable    the net payable the user saw; the server's recalculation must agree
 *                              (PURCHASE_TOTAL_CHANGED otherwise)
 * @param expenseMoneyAccountId firm-paid charges were paid from this account; null = unpaid
 * @param expensePaymentMode    how they were paid; null = cash for a cash account, else other
 */
public record ConfirmPurchaseCommand(Long firmId, Long actorUserId, UUID purchaseId, BigDecimal expectedNetPayable,
                                     UUID expenseMoneyAccountId, PaymentMode expensePaymentMode) {
}
