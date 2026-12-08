package com.mandi.domain.enums;

/**
 * What a payment allocation settles (Data Model 7.8): a purchase, a sale, or an opening balance
 * brought in from the paper books. Not stored: payment_allocations has one column per kind.
 */
public enum PaymentTargetType {
    PURCHASE,
    SALE,
    OPENING_BALANCE
}
