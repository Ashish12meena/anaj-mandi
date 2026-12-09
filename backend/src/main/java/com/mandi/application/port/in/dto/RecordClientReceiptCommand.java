package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.PaymentMode;

/**
 * Money received from a client (PRD 14.6).
 *
 * @param allocations the bills it settles and how much of each; null = the oldest dues first
 *                    (opening balance, then sales by date); empty = all of it is an advance
 */
public record RecordClientReceiptCommand(Long firmId, Long actorUserId, UUID clientId, LocalDate receiptDate,
                                         BigDecimal amount, UUID moneyAccountId, PaymentMode mode, String reference,
                                         String notes, List<Allocation> allocations) {

    /** @param billId a sale's id, or the id of an opening balance the client owed the firm */
    public record Allocation(UUID billId, BigDecimal amount) {
    }
}
