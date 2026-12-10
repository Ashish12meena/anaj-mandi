package com.mandi.api.v1.money.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Size;

import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.PaymentMode;

/**
 * Money the owner adds to or withdraws from the firm (PRD 13.3). Amount as a string, e.g. "200000.00".
 *
 * @param kind {@code OWNER_CAPITAL_IN} or {@code OWNER_WITHDRAWAL}
 */
public record RecordOwnerMoneyRequest(PaymentKind kind, LocalDate entryDate, BigDecimal amount, UUID moneyAccountId,
                                      PaymentMode mode, @Size(max = 100) String reference, @Size(max = 2000) String notes) {
}
