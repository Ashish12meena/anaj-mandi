package com.mandi.api.v1.expense.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.ExpenseCategoryKey;
import com.mandi.domain.enums.ExpensePaymentStatus;
import com.mandi.domain.enums.MoneyAccountType;
import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.RecordStatus;

/**
 * An expense (PRD 15). Amounts as strings.
 *
 * @param payment  null while unpaid
 * @param fromBill made from a charge paid by the firm on {@code purchase} or {@code sale}: it is
 *                 cancelled with that bill, not on its own
 */
public record ExpenseResponse(UUID id, String voucherNo, LocalDate expenseDate, Category category, String amount,
                              String payeeName, String description, ExpensePaymentStatus paymentStatus, Payment payment,
                              Bill purchase, Bill sale, Godown godown, boolean fromBill, RecordStatus status,
                              Instant createdAt, Instant cancelledAt, String cancelReason) {

    /** @param systemKey set on the seeded categories (the frontend translates them) */
    public record Category(UUID id, String nameEn, String nameHi, ExpenseCategoryKey systemKey) {
    }

    public record Account(UUID id, String name, MoneyAccountType type) {
    }

    public record Payment(UUID id, String voucherNo, LocalDate paymentDate, Account account, PaymentMode mode,
                          String reference) {
    }

    public record Bill(UUID id, String number) {
    }

    public record Godown(UUID id, String name) {
    }
}
