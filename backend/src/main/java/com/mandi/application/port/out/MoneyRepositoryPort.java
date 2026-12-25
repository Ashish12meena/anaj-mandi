package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.money.PaymentAllocation;
import com.mandi.domain.enums.PaymentKind;

/** Payments and expenses (db/migration/V1_11__money.sql). Grows with the money module. */
public interface MoneyRepositoryPort {

    /** Saves and flushes, so a database rule fails here. */
    Expense saveExpense(Expense expense);

    /** Saves and flushes, so a database rule fails here. */
    Payment savePayment(Payment payment);

    /** The expenses made from a purchase's firm-paid charge lines, active and cancelled (not other expenses linked to it). */
    List<Expense> findExpensesOfPurchase(long firmId, long purchaseId);

    /** The expenses made from a sale's firm-paid charge lines, active and cancelled (not other expenses linked to it). */
    List<Expense> findExpensesOfSale(long firmId, long saleId);

    /** As {@link #findExpensesOfPurchase}, locked (FOR UPDATE) in id order: cancelling the purchase, after its row. */
    List<Expense> lockExpensesOfPurchase(long firmId, long purchaseId);

    /** As {@link #findExpensesOfSale}, locked (FOR UPDATE) in id order: cancelling the sale, after its row. */
    List<Expense> lockExpensesOfSale(long firmId, long saleId);

    Optional<Expense> findExpense(long firmId, UUID publicId);

    /** The firm's expenses with these ids. */
    List<Expense> findExpensesById(long firmId, Collection<Long> ids);

    /** The expenses these payments paid. */
    List<Expense> findExpensesPaidBy(long firmId, Collection<Long> paymentIds);

    /** One expense, locked until the transaction ends (paying or cancelling it). */
    Optional<Expense> lockExpense(long firmId, UUID publicId);

    /** One page of expenses, newest first (date, then id), with the totals of all that match. */
    ExpensePage searchExpenses(long firmId, ExpenseSearchCriteria criteria);

    List<Payment> findPayments(long firmId, Collection<Long> paymentIds);

    /** The farmer's active payments, oldest first, locked (FOR UPDATE) for allocating. */
    List<Payment> lockFarmerPayments(long firmId, long farmerId);

    /** The client's active receipts, oldest first, locked (FOR UPDATE) for allocating. */
    List<Payment> lockClientReceipts(long firmId, long clientId);

    /** Amount allocated by active allocations, per payment (missing = nothing). */
    Map<Long, BigDecimal> allocatedAmounts(long firmId, Collection<Long> paymentIds);

    /** Saves and flushes, so a database rule fails here. */
    PaymentAllocation saveAllocation(PaymentAllocation allocation);

    /** One payment of this kind, by its public id. */
    Optional<Payment> findPayment(long firmId, PaymentKind kind, UUID publicId);

    /** One payment of this kind, locked until the transaction ends (cancelling: the payment, then what it settled). */
    Optional<Payment> lockPayment(long firmId, PaymentKind kind, UUID publicId);

    /** One page of payments, newest first (date, then id). */
    PaymentPage searchPayments(long firmId, PaymentSearchCriteria criteria);

    /** The allocations of these payments, active and released, oldest first. */
    List<PaymentAllocation> findAllocations(long firmId, Collection<Long> paymentIds);

    /** Cancelling a payment: its allocations are released, so what they settled is owed again (PRD 20.3). */
    int releasePaymentAllocations(long firmId, long paymentId, long userId, Instant at);
}
