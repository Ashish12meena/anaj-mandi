package com.mandi.application.port.out;

import java.util.Collection;
import java.util.List;

import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;

/** Payments and expenses (sql/v1/11_money.sql). Grows with the money module. */
public interface MoneyRepositoryPort {

    /** Saves and flushes, so a database rule fails here. */
    Expense saveExpense(Expense expense);

    /** Saves and flushes, so a database rule fails here. */
    Payment savePayment(Payment payment);

    /** The expenses made from a purchase's firm-paid charge lines, active and cancelled. */
    List<Expense> findExpensesOfPurchase(long firmId, long purchaseId);

    List<Payment> findPayments(long firmId, Collection<Long> paymentIds);
}
