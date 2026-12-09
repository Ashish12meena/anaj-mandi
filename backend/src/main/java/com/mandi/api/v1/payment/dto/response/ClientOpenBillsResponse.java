package com.mandi.api.v1.payment.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.PaymentTargetType;

/** Bills clients still owe, oldest first: opening balances, then sales by date. */
public record ClientOpenBillsResponse(List<Bill> bills) {

    /** {@code ref}: the bill number, null for an opening balance; {@code amount}: net receivable or opening balance. */
    public record Bill(UUID id, PaymentTargetType kind, String ref, LocalDate date, String amount, String paid,
                       String outstanding, FarmerPaymentResponse.Party client) {
    }
}
