package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.RecordStatus;

/** Money moved from one of the firm's cash or bank accounts to another (PRD 13.3): the total does not change. */
public record MoneyTransferResult(UUID id, String voucherNo, LocalDate transferDate, FarmerPaymentResult.Account from,
                                  FarmerPaymentResult.Account to, BigDecimal amount, PaymentMode mode, String reference,
                                  String notes, RecordStatus status, Instant createdAt, Instant cancelledAt,
                                  String cancelReason) {
}
