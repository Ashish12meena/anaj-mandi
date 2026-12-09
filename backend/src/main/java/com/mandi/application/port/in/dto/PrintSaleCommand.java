package com.mandi.application.port.in.dto;

import java.util.UUID;

import com.mandi.domain.enums.Language;
import com.mandi.domain.enums.PrintFormat;

public record PrintSaleCommand(Long firmId, Long actorUserId, UUID saleId, Language language, PrintFormat format) {
}
