package com.mandi.api.v1.payment.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.PaymentTargetType;

/** Bills still owed to farmers, oldest first: opening balances, then purchases by date. */
public record FarmerOpenBillsResponse(List<Bill> bills) {

    /** {@code ref}: the bill number, null for an opening balance; {@code lotRef}: the Boli Parchi No.; {@code amount}: net payable or opening balance. */
    public record Bill(UUID id, PaymentTargetType kind, String ref, String lotRef, LocalDate date, String amount, String paid,
                       String outstanding, FarmerPaymentResponse.Party farmer) {
    }
}
