package com.mandi.api.v1.opening.dto.request;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.mandi.domain.enums.OpeningEntryType;

/**
 * One opening balance; send the fields of its type (PRD 16.2).
 *
 * <ul>
 *   <li>MONEY_ACCOUNT: moneyAccountId, amount (+ balance; - overdrawn)</li>
 *   <li>FARMER: partyId, amount (+ the firm owes; - advance paid to the farmer)</li>
 *   <li>CLIENT: partyId, amount (+ the client owes; - advance from the client)</li>
 *   <li>STOCK: godownId, cropId, quantityKg, costPerKg, bagCount (optional)</li>
 *   <li>UNPAID_EXPENSE: expenseCategoryId, amount (owed), payeeName (optional)</li>
 * </ul>
 */
public record AddOpeningBalanceRequest(@NotNull OpeningEntryType type, UUID moneyAccountId, UUID partyId,
                                       UUID godownId, UUID cropId, UUID expenseCategoryId, BigDecimal amount,
                                       BigDecimal quantityKg, Integer bagCount, BigDecimal costPerKg,
                                       @Size(max = 100) String payeeName, @Size(max = 300) String notes) {
}
