package com.mandi.infrastructure.persistence;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.money.PaymentAllocation;
import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.RecordStatus;
import com.mandi.infrastructure.persistence.jpa.ExpenseCommandRepository;
import com.mandi.infrastructure.persistence.jpa.MoneyQueryRepository;
import com.mandi.infrastructure.persistence.jpa.PaymentAllocationCommandRepository;
import com.mandi.infrastructure.persistence.jpa.PaymentCommandRepository;

@Component
class MoneyRepositoryAdapter implements MoneyRepositoryPort {

    private final ExpenseCommandRepository expenses;
    private final PaymentCommandRepository payments;
    private final PaymentAllocationCommandRepository allocations;
    private final MoneyQueryRepository queries;

    MoneyRepositoryAdapter(ExpenseCommandRepository expenses, PaymentCommandRepository payments,
                           PaymentAllocationCommandRepository allocations, MoneyQueryRepository queries) {
        this.expenses = expenses;
        this.payments = payments;
        this.allocations = allocations;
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

    @Override
    public List<Payment> lockFarmerPayments(long firmId, long farmerId) {
        return queries.lockPartyPayments(firmId, farmerId, PaymentKind.FARMER_PAYMENT, RecordStatus.ACTIVE);
    }

    @Override
    public Map<Long, BigDecimal> allocatedAmounts(long firmId, Collection<Long> paymentIds) {
        Map<Long, BigDecimal> result = new HashMap<>();
        if (paymentIds.isEmpty()) {
            return result;
        }
        for (Object[] row : queries.allocatedAmounts(firmId, paymentIds, AllocationStatus.ACTIVE)) {
            result.put((Long) row[0], (BigDecimal) row[1]);
        }
        return result;
    }

    @Override
    public PaymentAllocation saveAllocation(PaymentAllocation allocation) {
        Objects.requireNonNull(allocation.getFirmId(), "firmId");
        return allocations.saveAndFlush(allocation);
    }
}
