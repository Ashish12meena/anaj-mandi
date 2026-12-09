package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.PaymentMode;

/** Paying an unpaid expense in full (PRD 15.3). */
public record PayExpenseCommand(Long firmId, Long actorUserId, UUID expenseId, LocalDate paymentDate, UUID moneyAccountId,
                                PaymentMode mode, String reference) {
}
