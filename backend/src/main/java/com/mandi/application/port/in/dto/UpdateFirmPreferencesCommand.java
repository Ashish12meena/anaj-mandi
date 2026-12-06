package com.mandi.application.port.in.dto;

import java.util.UUID;

import com.mandi.domain.enums.Language;
import com.mandi.domain.enums.StockReceiptMode;

/** All four preferences are sent together; unchanged ones keep their value. */
public record UpdateFirmPreferencesCommand(Long actorUserId, Long firmId, StockReceiptMode stockReceiptMode,
                                           Language defaultBillLanguage, UUID defaultGodownId, UUID defaultMandiId) {
}
