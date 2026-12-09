package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * A client's ledger (PRD 14.6): every journal entry that changed what they owe the firm, oldest
 * first. Entries have the farmer statement's shape; a cancellation shows as its own entry.
 *
 * @param balance what the client owes the firm now (negative = an advance from the client)
 * @param entries each {@code change}: + the client owes more, - less; source SALE, PAYMENT or OPENING_BALANCE_ENTRY
 */
public record ClientStatementResult(UUID clientId, BigDecimal balance, List<FarmerStatementResult.Entry> entries) {
}
