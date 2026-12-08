package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.PaymentMode;

/**
 * A payment to a farmer (PRD 12.2).
 *
 * @param allocations the bills it settles and how much of each; null = the oldest dues first
 *                    (opening balance, then purchases by date); empty = all of it is an advance
 */
public record RecordFarmerPaymentCommand(Long firmId, Long actorUserId, UUID farmerId, LocalDate paymentDate,
                                         BigDecimal amount, UUID moneyAccountId, PaymentMode mode, String reference,
                                         String notes, List<Allocation> allocations) {

    /** @param billId a purchase's id, or the id of an opening balance the firm owed the farmer */
    public record Allocation(UUID billId, BigDecimal amount) {
    }
}
