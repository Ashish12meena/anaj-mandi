package com.mandi.api.v1.firm.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

import com.mandi.domain.enums.Language;
import com.mandi.domain.enums.StockReceiptMode;

/**
 * Stock and bill preferences (PRD 4.3), all sent together.
 *
 * @param defaultGodownId one of the firm's active godowns
 * @param defaultMandiId  the public id of one of the firm's mandis
 */
public record UpdateFirmPreferencesRequest(
        @NotNull StockReceiptMode stockReceiptMode,
        @NotNull Language defaultBillLanguage,
        @NotNull UUID defaultGodownId,
        @NotNull UUID defaultMandiId) {
}
