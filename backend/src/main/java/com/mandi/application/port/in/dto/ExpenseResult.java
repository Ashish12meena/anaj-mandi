package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.ExpenseCategoryKey;
import com.mandi.domain.enums.ExpensePaymentStatus;
import com.mandi.domain.enums.MoneyAccountType;
import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.RecordStatus;

/**
 * An expense (PRD 15).
 *
 * @param payment  the payment that paid it; null while unpaid
 * @param purchase the purchase it relates to, or whose charge line made it; null if none
 * @param fromBill made from a charge line paid by the firm (PRD 15.4): it is cancelled with its purchase or sale
 */
public record ExpenseResult(UUID id, String voucherNo, LocalDate expenseDate, Category category, BigDecimal amount,
                            String payeeName, String description, ExpensePaymentStatus paymentStatus, Payment payment,
                            Bill purchase, Bill sale, Godown godown, boolean fromBill, RecordStatus status,
                            Instant createdAt, Instant cancelledAt, String cancelReason) {

    public record Category(UUID id, String nameEn, String nameHi, ExpenseCategoryKey systemKey) {
    }

    public record Account(UUID id, String name, MoneyAccountType type) {
    }

    public record Payment(UUID id, String voucherNo, LocalDate paymentDate, Account account, PaymentMode mode,
                          String reference) {
    }

    /** A purchase or sale: its id and number. */
    public record Bill(UUID id, String number) {
    }

    public record Godown(UUID id, String name) {
    }
}
