package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.PaymentMode;

public record RecordMoneyTransferCommand(Long firmId, Long actorUserId, LocalDate transferDate, UUID fromAccountId,
                                         UUID toAccountId, BigDecimal amount, PaymentMode mode, String reference,
                                         String notes) {
}
