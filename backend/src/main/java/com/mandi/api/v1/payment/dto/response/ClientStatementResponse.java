package com.mandi.api.v1.payment.dto.response;

import java.util.List;
import java.util.UUID;

/**
 * A client's ledger, oldest first. {@code balance}: what the client owes the firm now (negative =
 * advance). Each entry's {@code change}: + the client owes more, - less.
 */
public record ClientStatementResponse(UUID clientId, String balance, List<FarmerStatementResponse.Entry> entries) {
}
