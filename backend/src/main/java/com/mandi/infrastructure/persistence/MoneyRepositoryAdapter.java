package com.mandi.infrastructure.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.mandi.application.port.out.ExpensePage;
import com.mandi.application.port.out.ExpenseSearchCriteria;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.PaymentPage;
import com.mandi.application.port.out.PaymentSearchCriteria;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.money.PaymentAllocation;
import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.ExpensePaymentStatus;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.RecordStatus;
import com.mandi.infrastructure.persistence.jpa.ExpenseCommandRepository;
import com.mandi.infrastructure.persistence.jpa.MoneyQueryRepository;
import com.mandi.infrastructure.persistence.jpa.PaymentAllocationCommandRepository;
import com.mandi.infrastructure.persistence.jpa.PaymentCommandRepository;

@Component
class MoneyRepositoryAdapter implements MoneyRepositoryPort {

    private static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1);
    private static final LocalDate LATEST = LocalDate.of(9999, 12, 31);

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
    public List<Expense> findExpensesOfSale(long firmId, long saleId) {
        return queries.findBySale(firmId, saleId);
    }

    @Override
    public List<Expense> lockExpensesOfPurchase(long firmId, long purchaseId) {
        return queries.lockByPurchase(firmId, purchaseId);
    }

    @Override
    public List<Expense> lockExpensesOfSale(long firmId, long saleId) {
        return queries.lockBySale(firmId, saleId);
    }

    @Override
    public Optional<Expense> findExpense(long firmId, UUID publicId) {
        return queries.findExpense(firmId, publicId);
    }

    @Override
    public List<Expense> findExpensesById(long firmId, Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : queries.findExpensesById(firmId, ids);
    }

    @Override
    public List<Expense> findExpensesPaidBy(long firmId, Collection<Long> paymentIds) {
        return paymentIds.isEmpty() ? List.of() : queries.findExpensesPaidBy(firmId, paymentIds);
    }

    @Override
    public Optional<Expense> lockExpense(long firmId, UUID publicId) {
        return queries.lockExpense(firmId, publicId);
    }

    @Override
    public ExpensePage searchExpenses(long firmId, ExpenseSearchCriteria c) {
        String search = like(c.search());
        // No date filter: the whole range, so the parameters always have a value and a type.
        LocalDate from = c.from() == null ? EARLIEST : c.from();
        LocalDate to = c.to() == null ? LATEST : c.to();
        Page<Expense> page = queries.searchExpenses(firmId, from, to, c.categoryId(), c.moneyAccountId(), c.paymentStatus(),
                c.status(), search, PageRequest.of(c.page(), c.size()));
        BigDecimal active = queries.sumExpenses(firmId, from, to, c.categoryId(), c.moneyAccountId(), c.paymentStatus(),
                c.status(), search, RecordStatus.ACTIVE, null);
        BigDecimal unpaid = queries.sumExpenses(firmId, from, to, c.categoryId(), c.moneyAccountId(), c.paymentStatus(),
                c.status(), search, RecordStatus.ACTIVE, ExpensePaymentStatus.UNPAID);
        long unpaidCount = queries.countExpenses(firmId, from, to, c.categoryId(), c.moneyAccountId(), c.paymentStatus(),
                c.status(), search, RecordStatus.ACTIVE, ExpensePaymentStatus.UNPAID);
        return new ExpensePage(page.getContent(), page.getTotalElements(), money(active), money(unpaid), unpaidCount);
    }

    private static BigDecimal money(BigDecimal sum) {
        return sum == null ? BigDecimal.ZERO.setScale(2) : sum.setScale(2);
    }

    /** A case-blind LIKE pattern for the text, with LIKE's own characters escaped; null when blank. */
    private static String like(String text) {
        return text == null || text.isBlank() ? null
                : "%" + text.strip().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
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
    public List<Payment> lockClientReceipts(long firmId, long clientId) {
        return queries.lockPartyPayments(firmId, clientId, PaymentKind.CLIENT_RECEIPT, RecordStatus.ACTIVE);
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

    @Override
    public Optional<Payment> findPayment(long firmId, PaymentKind kind, UUID publicId) {
        return queries.findPayment(firmId, kind, publicId);
    }

    @Override
    public Optional<Payment> lockPayment(long firmId, PaymentKind kind, UUID publicId) {
        return queries.lockPayment(firmId, kind, publicId);
    }

    @Override
    public PaymentPage searchPayments(long firmId, PaymentSearchCriteria c) {
        String search = like(c.search());
        Page<Payment> page = queries.searchPayments(firmId, c.kind(), c.from(), c.to(), c.partyId(), c.moneyAccountId(),
                c.mode(), c.status(), search, PageRequest.of(c.page(), c.size()));
        BigDecimal activeAmount = queries.sumPayments(firmId, c.kind(), c.from(), c.to(), c.partyId(), c.moneyAccountId(),
                c.mode(), c.status(), search, RecordStatus.ACTIVE);
        return new PaymentPage(page.getContent(), page.getTotalElements(),
                activeAmount == null ? BigDecimal.ZERO.setScale(2) : activeAmount);
    }

    @Override
    public List<PaymentAllocation> findAllocations(long firmId, Collection<Long> paymentIds) {
        return paymentIds.isEmpty() ? List.of() : queries.findAllocations(firmId, paymentIds);
    }

    @Override
    public int releasePaymentAllocations(long firmId, long paymentId, long userId, Instant at) {
        return payments.releaseAllocations(firmId, paymentId, userId, at, AllocationStatus.ACTIVE, AllocationStatus.RELEASED);
    }
}
