package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.RecordStatus;

/**
 * Money received from a client (PRD 14.6) with the bills it settled. The account and allocations
 * have the farmer payment's shape.
 *
 * @param applied     what its active allocations settle
 * @param advance     the rest, not applied to any bill (0 once cancelled)
 * @param allocations active and released, oldest first; a bill is a sale or an opening balance
 */
public record ClientReceiptResult(UUID id, String voucherNo, LocalDate receiptDate, Client client, BigDecimal amount,
                                  FarmerPaymentResult.Account account, PaymentMode mode, String reference, String notes,
                                  RecordStatus status, BigDecimal applied, BigDecimal advance,
                                  List<FarmerPaymentResult.Allocation> allocations, Instant createdAt,
                                  Instant cancelledAt, String cancelReason) {

    public record Client(UUID id, String name, String village) {
    }
}
