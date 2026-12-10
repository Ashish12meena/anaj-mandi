package com.mandi.api.v1.money.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Size;

import com.mandi.domain.enums.PaymentMode;

/** Money moved between two of the firm's cash and bank accounts (PRD 13.3). Amount as a string. */
public record RecordMoneyTransferRequest(LocalDate transferDate, UUID fromAccountId, UUID toAccountId, BigDecimal amount,
                                         PaymentMode mode, @Size(max = 100) String reference,
                                         @Size(max = 2000) String notes) {
}
