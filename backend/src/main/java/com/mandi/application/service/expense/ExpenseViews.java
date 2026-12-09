package com.mandi.application.service.expense;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.mandi.application.port.in.dto.ExpenseResult;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.port.out.SaleRepositoryPort;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.sales.Sale;

/** Builds {@link ExpenseResult}s, reading what they name in a few queries for a whole page. */
@Component
class ExpenseViews {

    private final MoneyRepositoryPort money;
    private final LedgerRepositoryPort ledger;
    private final PurchaseRepositoryPort purchases;
    private final SaleRepositoryPort sales;
    private final GodownRepositoryPort godowns;

    ExpenseViews(MoneyRepositoryPort money, LedgerRepositoryPort ledger, PurchaseRepositoryPort purchases,
                 SaleRepositoryPort sales, GodownRepositoryPort godowns) {
        this.money = money;
        this.ledger = ledger;
        this.purchases = purchases;
        this.sales = sales;
        this.godowns = godowns;
    }

    ExpenseResult one(long firmId, Expense e) {
        return all(firmId, List.of(e)).getFirst();
    }

    List<ExpenseResult> all(long firmId, List<Expense> expenses) {
        if (expenses.isEmpty()) {
            return List.of();
        }
        Map<Long, ExpenseCategory> categories = byId(ledger.findCategories(firmId), ExpenseCategory::getId);
        Map<Long, MoneyAccount> accounts = byId(ledger.findMoneyAccounts(firmId), MoneyAccount::getId);
        Map<Long, Payment> payments = byId(money.findPayments(firmId, ids(expenses, Expense::getPaymentId)), Payment::getId);
        Map<Long, Purchase> bought = byId(purchases.findAllById(firmId, ids(expenses, Expense::getPurchaseId)), Purchase::getId);
        Map<Long, Sale> sold = byId(sales.findAllById(firmId, ids(expenses, Expense::getSaleId)), Sale::getId);
        Map<Long, Godown> places = expenses.stream().anyMatch(e -> e.getGodownId() != null)
                ? byId(godowns.findAll(firmId), Godown::getId) : Map.of();

        return expenses.stream().map(e -> {
            ExpenseCategory c = categories.get(e.getExpenseCategoryId());
            Payment p = e.getPaymentId() == null ? null : payments.get(e.getPaymentId());
            MoneyAccount a = p == null ? null : accounts.get(p.getMoneyAccountId());
            Purchase pu = e.getPurchaseId() == null ? null : bought.get(e.getPurchaseId());
            Sale sa = e.getSaleId() == null ? null : sold.get(e.getSaleId());
            Godown g = e.getGodownId() == null ? null : places.get(e.getGodownId());
            return new ExpenseResult(e.getPublicId(), e.getVoucherNo(), e.getExpenseDate(),
                    new ExpenseResult.Category(c.getPublicId(), c.getNameEn(), c.getNameHi(), c.getSystemKey()),
                    e.getAmount(), e.getPayeeName(), e.getDescription(), e.getPaymentStatus(),
                    p == null ? null : new ExpenseResult.Payment(p.getPublicId(), p.getVoucherNo(), p.getPaymentDate(),
                            a == null ? null : new ExpenseResult.Account(a.getPublicId(), a.getName(), a.getType()),
                            p.getMode(), p.getReference()),
                    pu == null ? null : new ExpenseResult.Bill(pu.getPublicId(), pu.getPurchaseNo()),
                    sa == null ? null : new ExpenseResult.Bill(sa.getPublicId(), sa.getSaleNo()),
                    g == null ? null : new ExpenseResult.Godown(g.getPublicId(), g.getName()),
                    e.isFromBill(), e.getStatus(), e.getCreatedAt(), e.getCancelledAt(), e.getCancelReason());
        }).toList();
    }

    private static List<Long> ids(List<Expense> expenses, Function<Expense, Long> id) {
        return expenses.stream().map(id).filter(Objects::nonNull).distinct().toList();
    }

    private static <T> Map<Long, T> byId(List<T> items, Function<T, Long> id) {
        return items.stream().collect(Collectors.toMap(id, Function.identity()));
    }
}
