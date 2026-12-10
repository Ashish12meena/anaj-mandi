package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.RecordStatus;

/**
 * Money the owner put into the firm or took out of it (PRD 13.3): not income, not an expense.
 *
 * @param voucherNo RCT/... when added, PAY/... when withdrawn
 */
public record OwnerMoneyResult(UUID id, String voucherNo, PaymentKind kind, LocalDate entryDate,
                               FarmerPaymentResult.Account account, BigDecimal amount, PaymentMode mode, String reference,
                               String notes, RecordStatus status, Instant createdAt, Instant cancelledAt,
                               String cancelReason) {
}
