package com.mandi.api.v1.payment.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.RecordStatus;

/**
 * A client receipt with the bills it settled (a bill is a sale or an opening balance). {@code applied}:
 * what its active allocations settle; {@code advance}: the rest (0 once cancelled). Amounts are
 * strings with 2 decimals; the parts have the farmer payment's shape.
 */
public record ClientReceiptResponse(UUID id, String voucherNo, LocalDate receiptDate, FarmerPaymentResponse.Party client,
                                    String amount, FarmerPaymentResponse.Account account, PaymentMode mode,
                                    String reference, String notes, RecordStatus status, String applied, String advance,
                                    List<FarmerPaymentResponse.Allocation> allocations, Instant createdAt,
                                    Instant cancelledAt, String cancelReason) {
}
