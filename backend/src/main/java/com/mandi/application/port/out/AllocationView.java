package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.AllocationStatus;

/** Part of a payment applied to a purchase or sale, with the payment's voucher (PRD 12.3). */
public record AllocationView(UUID paymentId, String voucherNo, LocalDate paymentDate, BigDecimal amount,
                             AllocationStatus status) {
}
