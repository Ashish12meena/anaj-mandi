package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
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
 * A farmer payment (PRD 12.2) with the bills it settled.
 *
 * @param applied     what its active allocations settle
 * @param advance     the rest, not applied to any bill (0 once cancelled)
 * @param allocations active and released, oldest first
 */
public record FarmerPaymentResult(UUID id, String voucherNo, LocalDate paymentDate, Farmer farmer, BigDecimal amount,
                                  Account account, PaymentMode mode, String reference, String notes,
                                  RecordStatus status, BigDecimal applied, BigDecimal advance,
                                  List<Allocation> allocations, Instant createdAt, Instant cancelledAt,
                                  String cancelReason) {

    public record Farmer(UUID id, String name, String village) {
    }

    public record Account(UUID id, String name, MoneyAccountType type) {
    }

    /** @param billRef the purchase's bill number; null for an opening balance */
    public record Allocation(UUID billId, PaymentTargetType billKind, String billRef, LocalDate billDate,
                             BigDecimal amount, AllocationStatus status) {
    }
}
