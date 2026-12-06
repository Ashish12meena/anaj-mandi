package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.mandi.domain.enums.OpeningEntryType;

/**
 * One opening balance; which fields apply depends on {@code type} (PRD 16.2).
 *
 * @param amount money account, farmer, client: signed (farmer: + the firm owes, - advance; client:
 *               + the client owes, - advance; money: + balance). Unpaid expense: the amount owed.
 *               Stock: ignored, the value is quantity x cost
 */
public record AddOpeningBalanceCommand(Long actorUserId, Long firmId, OpeningEntryType type, UUID moneyAccountId,
                                       UUID partyId, UUID godownId, UUID cropId, UUID expenseCategoryId,
                                       BigDecimal amount, BigDecimal quantityKg, Integer bagCount,
                                       BigDecimal costPerKg, String payeeName, String notes) {
}
