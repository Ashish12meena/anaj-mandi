package com.mandi.infrastructure.persistence;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.mandi.application.port.out.ReportRepositoryPort;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.ExpensePaymentStatus;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.RecordStatus;
import com.mandi.infrastructure.persistence.jpa.ReportQueryRepository;

@Component
class ReportRepositoryAdapter implements ReportRepositoryPort {

    /** Before any record can be dated: "from the first record". */
    private static final LocalDate START = LocalDate.of(2000, 1, 1);

    private final ReportQueryRepository queries;

    ReportRepositoryAdapter(ReportQueryRepository queries) {
        this.queries = queries;
    }

    @Override
    public List<AccountTotal> accountTotals(long firmId, LocalDate from, LocalDate to) {
        return queries.accountTotals(firmId, from == null ? START : from, to).stream()
                .map(r -> new AccountTotal((Long) r[0], (Long) r[1], money(r[2]), money(r[3]))).toList();
    }

    @Override
    public DocumentTotals purchaseTotals(long firmId, LocalDate from, LocalDate to) {
        return totals(queries.purchaseTotals(firmId, DocumentStatus.CONFIRMED, start(from), to));
    }

    @Override
    public DocumentTotals saleTotals(long firmId, LocalDate from, LocalDate to) {
        return totals(queries.saleTotals(firmId, DocumentStatus.CONFIRMED, start(from), to));
    }

    @Override
    public List<Sale> confirmedSales(long firmId, LocalDate from, LocalDate to) {
        return queries.confirmedSales(firmId, DocumentStatus.CONFIRMED, start(from), to);
    }

    @Override
    public List<ChargeTotal> purchaseCharges(long firmId, LocalDate from, LocalDate to) {
        return charges(queries.purchaseCharges(firmId, DocumentStatus.CONFIRMED, start(from), to));
    }

    @Override
    public List<ChargeTotal> saleCharges(long firmId, LocalDate from, LocalDate to) {
        return charges(queries.saleCharges(firmId, DocumentStatus.CONFIRMED, start(from), to));
    }

    @Override
    public List<ExpenseTotal> expenseTotals(long firmId, LocalDate from, LocalDate to) {
        return queries.expenseTotals(firmId, RecordStatus.ACTIVE, ExpensePaymentStatus.PAID, start(from), to).stream()
                .map(r -> new ExpenseTotal((Long) r[0], (Long) r[1], money(r[2]), money(r[3]), money(r[4]))).toList();
    }

    @Override
    public List<Purchase> latestPurchases(long firmId, int limit) {
        return queries.latestPurchases(firmId, DocumentStatus.CONFIRMED, PageRequest.of(0, limit));
    }

    @Override
    public List<Sale> latestSales(long firmId, int limit) {
        return queries.latestSales(firmId, DocumentStatus.CONFIRMED, PageRequest.of(0, limit));
    }

    @Override
    public List<Payment> latestPartyMoney(long firmId, int limit) {
        return queries.latestPayments(firmId, RecordStatus.ACTIVE, List.of(PaymentKind.FARMER_PAYMENT, PaymentKind.CLIENT_RECEIPT),
                PageRequest.of(0, limit));
    }

    @Override
    public List<Expense> latestExpenses(long firmId, int limit) {
        return queries.latestExpenses(firmId, RecordStatus.ACTIVE, PageRequest.of(0, limit));
    }

    private static LocalDate start(LocalDate from) {
        return from == null ? START : from;
    }

    private static DocumentTotals totals(List<Object[]> rows) {
        Object[] r = rows.getFirst();
        return new DocumentTotals((Long) r[0], money(r[1]).setScale(3), money(r[2]));
    }

    private static List<ChargeTotal> charges(List<Object[]> rows) {
        return rows.stream().map(r -> new ChargeTotal((Long) r[0], (String) r[1], (String) r[2], (ChargeTreatment) r[3], (Long) r[4],
                money(r[5]))).toList();
    }

    /** A sum, 0 when there was nothing to add, to 2 places. */
    private static BigDecimal money(Object value) {
        return value == null ? BigDecimal.ZERO.setScale(2) : ((BigDecimal) value).setScale(Math.max(2, ((BigDecimal) value).scale()));
    }
}
