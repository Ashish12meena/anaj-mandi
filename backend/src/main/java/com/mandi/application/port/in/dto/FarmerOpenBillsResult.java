package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.PaymentTargetType;

/** Bills still owed to farmers, oldest first (opening balances, then purchases by date). */
public record FarmerOpenBillsResult(List<Bill> bills) {

    /**
     * @param ref    the purchase's bill number; null for an opening balance
     * @param lotRef the purchase's Boli Parchi No.; null when none
     * @param amount the purchase's net payable, or the opening balance
     */
    public record Bill(UUID id, PaymentTargetType kind, String ref, String lotRef, LocalDate date, BigDecimal amount, BigDecimal paid,
                       BigDecimal outstanding, FarmerPaymentResult.Farmer farmer) {
    }
}
