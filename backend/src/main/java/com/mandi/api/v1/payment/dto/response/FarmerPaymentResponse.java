package com.mandi.api.v1.payment.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.MoneyAccountType;
import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.PaymentTargetType;
import com.mandi.domain.enums.RecordStatus;

/**
 * A farmer payment with the bills it settled. {@code applied}: what its active allocations settle;
 * {@code advance}: the rest (0 once cancelled). Amounts are strings with 2 decimals.
 */
public record FarmerPaymentResponse(UUID id, String voucherNo, LocalDate paymentDate, Party farmer, String amount,
                                    Account account, PaymentMode mode, String reference, String notes,
                                    RecordStatus status, String applied, String advance, List<Allocation> allocations,
                                    Instant createdAt, Instant cancelledAt, String cancelReason) {

    public record Party(UUID id, String name, String village) {
    }

    public record Account(UUID id, String name, MoneyAccountType type) {
    }

    /** {@code billRef}: the bill number, null for an opening balance. */
    public record Allocation(UUID billId, PaymentTargetType billKind, String billRef, LocalDate billDate, String amount,
                             AllocationStatus status) {
    }
}
