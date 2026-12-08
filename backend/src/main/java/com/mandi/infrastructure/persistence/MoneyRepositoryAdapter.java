package com.mandi.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.infrastructure.persistence.jpa.ExpenseCommandRepository;
import com.mandi.infrastructure.persistence.jpa.MoneyQueryRepository;
import com.mandi.infrastructure.persistence.jpa.PaymentCommandRepository;

@Component
class MoneyRepositoryAdapter implements MoneyRepositoryPort {

    private final ExpenseCommandRepository expenses;
    private final PaymentCommandRepository payments;
    private final MoneyQueryRepository queries;

    MoneyRepositoryAdapter(ExpenseCommandRepository expenses, PaymentCommandRepository payments, MoneyQueryRepository queries) {
        this.expenses = expenses;
        this.payments = payments;
        this.queries = queries;
    }

    @Override
    public Expense saveExpense(Expense expense) {
        Objects.requireNonNull(expense.getFirmId(), "firmId");
        return expenses.saveAndFlush(expense);
    }

    @Override
    public Payment savePayment(Payment payment) {
        Objects.requireNonNull(payment.getFirmId(), "firmId");
        return payments.saveAndFlush(payment);
    }

    @Override
    public List<Expense> findExpensesOfPurchase(long firmId, long purchaseId) {
        return queries.findByPurchase(firmId, purchaseId);
    }

    @Override
    public List<Payment> findPayments(long firmId, Collection<Long> paymentIds) {
        return paymentIds.isEmpty() ? List.of() : queries.findPayments(firmId, paymentIds);
    }
}
