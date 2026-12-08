package com.mandi.application.port.in.dto;

import java.util.UUID;

import com.mandi.domain.enums.Language;
import com.mandi.domain.enums.PrintFormat;

public record PrintPurchaseCommand(Long firmId, Long actorUserId, UUID purchaseId, Language language,
                                   PrintFormat format) {
}
