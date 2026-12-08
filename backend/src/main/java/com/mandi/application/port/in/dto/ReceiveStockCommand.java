package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ReceiveStockCommand(Long firmId, Long actorUserId, UUID purchaseId, LocalDate receiptDate, UUID godownId,
                                  BigDecimal quantityKg, Integer bagCount, String notes) {
}
