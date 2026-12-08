package com.mandi.api.v1.payment.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Size;

import com.mandi.domain.enums.PaymentMode;

/**
 * Money paid to a farmer (PRD 12.2). Amounts as strings, e.g. "25000.00".
 *
 * @param allocations the bills it settles; leave out to settle the oldest dues first; [] = all advance
 */
public record RecordFarmerPaymentRequest(UUID farmerId, LocalDate paymentDate, BigDecimal amount, UUID moneyAccountId,
                                         PaymentMode mode, @Size(max = 100) String reference,
                                         @Size(max = 2000) String notes,
                                         @Size(max = 500) List<Allocation> allocations) {

    /** @param billId a purchase's id, or an opening balance's id (from the open bills list) */
    public record Allocation(UUID billId, BigDecimal amount) {
    }
}
