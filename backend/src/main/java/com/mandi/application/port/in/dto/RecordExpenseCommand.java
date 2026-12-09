package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.PaymentMode;

/**
 * A new expense (PRD 15.1).
 *
 * @param paidNow        true: paid from {@code moneyAccountId} by {@code mode} on the expense date; false: unpaid
 *                       (the account, mode and reference are then ignored)
 * @param purchaseId     optional: the confirmed purchase it relates to (not with {@code saleId})
 * @param saleId         optional: the confirmed sale it relates to
 * @param godownId       optional: the godown it relates to
 */
public record RecordExpenseCommand(Long firmId, Long actorUserId, LocalDate expenseDate, UUID categoryId, BigDecimal amount,
                                   String payeeName, Boolean paidNow, UUID moneyAccountId, PaymentMode mode,
                                   String reference, UUID purchaseId, UUID saleId, UUID godownId, String description) {
}
