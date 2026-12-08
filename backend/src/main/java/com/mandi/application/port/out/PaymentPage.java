package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.util.List;

import com.mandi.domain.entity.money.Payment;

/**
 * One page of payments, how many match in all, and the total amount of the active ones that match
 * (cancelled payments moved no money).
 */
public record PaymentPage(List<Payment> items, long total, BigDecimal activeAmount) {
}
