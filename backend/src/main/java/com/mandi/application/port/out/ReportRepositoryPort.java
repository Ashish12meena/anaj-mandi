package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.enums.ChargeTreatment;

/**
 * Totals for reports, the financial overview and the dashboard (PRD 17.3, 19). Read only. A null
 * {@code from} means "from the first record"; dates are inclusive.
 */
public interface ReportRepositoryPort {

    /** Debits and credits per ledger account and party (null when the line has none), on entries dated from..to. */
    List<AccountTotal> accountTotals(long firmId, LocalDate from, LocalDate to);

    /** Confirmed purchases dated from..to: how many, net weight, net payable. */
    DocumentTotals purchaseTotals(long firmId, LocalDate from, LocalDate to);

    /** Confirmed sales dated from..to: how many, quantity, net receivable. */
    DocumentTotals saleTotals(long firmId, LocalDate from, LocalDate to);

    /** Confirmed sales dated from..to, oldest first (date, then id). */
    List<Sale> confirmedSales(long firmId, LocalDate from, LocalDate to);

    /** Charge lines in use (not removed) on confirmed purchases dated from..to, per charge (rule, or name for a one-off) and treatment. */
    List<ChargeTotal> purchaseCharges(long firmId, LocalDate from, LocalDate to);

    /** The same for confirmed sales. */
    List<ChargeTotal> saleCharges(long firmId, LocalDate from, LocalDate to);

    /** Active expenses dated from..to, per category: how many, paid, unpaid, and how much came from bill charges. */
    List<ExpenseTotal> expenseTotals(long firmId, LocalDate from, LocalDate to);

    /** The latest confirmed purchases, by confirmation time. */
    List<Purchase> latestPurchases(long firmId, int limit);

    /** The latest confirmed sales, by confirmation time. */
    List<Sale> latestSales(long firmId, int limit);

    /** The latest active farmer payments and client receipts, by entry time. */
    List<Payment> latestPartyMoney(long firmId, int limit);

    /** The latest active expenses entered by hand (not from a bill's charge), by entry time. */
    List<Expense> latestExpenses(long firmId, int limit);

    record AccountTotal(long ledgerAccountId, Long partyId, BigDecimal debit, BigDecimal credit) {

        public BigDecimal net() {
            return debit.subtract(credit);
        }
    }

    record DocumentTotals(long count, BigDecimal weightKg, BigDecimal amount) {
    }

    /** {@code chargeRuleId} null for a one-off charge. */
    record ChargeTotal(Long chargeRuleId, String nameEn, String nameHi, ChargeTreatment treatment, long count, BigDecimal amount) {
    }

    record ExpenseTotal(long categoryId, long count, BigDecimal paid, BigDecimal unpaid, BigDecimal fromBills) {
    }
}
