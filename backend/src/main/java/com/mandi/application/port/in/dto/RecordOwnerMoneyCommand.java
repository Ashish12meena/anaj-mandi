package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.PaymentMode;

/** @param kind {@code OWNER_CAPITAL_IN} (the owner adds money) or {@code OWNER_WITHDRAWAL} (the owner takes it out) */
public record RecordOwnerMoneyCommand(Long firmId, Long actorUserId, PaymentKind kind, LocalDate entryDate, BigDecimal amount,
                                      UUID moneyAccountId, PaymentMode mode, String reference, String notes) {
}
