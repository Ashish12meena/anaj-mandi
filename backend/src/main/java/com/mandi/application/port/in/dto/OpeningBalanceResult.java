package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.ExpenseCategoryKey;
import com.mandi.domain.enums.OpeningEntryType;
import com.mandi.domain.enums.RecordStatus;

/**
 * One opening balance with the names of what it is for. Only the fields of its type are set.
 *
 * @param amount     signed as entered; for stock, the value
 * @param stockShort a stock entry whose quantity is no longer all in the godown: it cannot be cancelled
 */
public record OpeningBalanceResult(UUID id, OpeningEntryType type, LocalDate asOfDate, BigDecimal amount,
                                   RecordStatus status,
                                   UUID moneyAccountId, String moneyAccountName,
                                   UUID partyId, String partyName, String partyVillage,
                                   UUID godownId, String godownName,
                                   UUID cropId, String cropNameEn, String cropNameHi,
                                   UUID expenseCategoryId, String categoryNameEn, String categoryNameHi,
                                   ExpenseCategoryKey categoryKey,
                                   BigDecimal quantityKg, Integer bagCount, BigDecimal costPerKg,
                                   String payeeName, String notes, Instant createdAt,
                                   Instant cancelledAt, String cancelReason, boolean stockShort) {
}
