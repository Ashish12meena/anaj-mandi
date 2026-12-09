package com.mandi.api.v1.expense.dto.request;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Size;

import com.mandi.domain.enums.PaymentMode;

/** Paying an unpaid expense in full (PRD 15.3). */
public record PayExpenseRequest(LocalDate paymentDate, UUID moneyAccountId, PaymentMode mode,
                                @Size(max = 500) String reference) {
}
