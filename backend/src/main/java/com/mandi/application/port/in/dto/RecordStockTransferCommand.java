package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record RecordStockTransferCommand(Long firmId, Long actorUserId, LocalDate transferDate, UUID cropId,
                                         UUID fromGodownId, UUID toGodownId, BigDecimal quantityKg, Integer bagCount,
                                         String notes) {
}
