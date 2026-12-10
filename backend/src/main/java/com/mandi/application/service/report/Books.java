package com.mandi.application.service.report;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.mandi.application.port.in.dto.FinancialOverviewResult;
import com.mandi.application.port.in.dto.ProfitReportResult;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.ReportRepositoryPort;
import com.mandi.application.port.out.ReportRepositoryPort.AccountTotal;
import com.mandi.application.service.ledger.JournalPoster;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.enums.AccountType;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * Profit and the firm's position, read from the balances of the books (PRD 17.3, 19.6). Every figure is a
 * sum of journal lines, so profit agrees with the ledgers and the position always balances: assets less
 * liabilities equal the owner's side.
 */
@Component
class Books {

    static final String SALES = "sales";
    static final String SALE_DEDUCTIONS = "sale_invoice_deductions";
    static final String COST_OF_GOODS = "cost_of_goods_sold";
    static final String FARMER_DEDUCTIONS = "farmer_deductions_recovered";
    static final String APPROVED_DEDUCTIONS = "farmer_adjustments_recovered";
    static final String STOCK_GAIN = "stock_adjustment_gain";
    static final String STOCK_LOSS = "stock_adjustment_loss";
    static final String STOCK = "stock";
    static final String IN_TRANSIT = "stock_in_transit";
    static final String EXPENSES_PAYABLE = "expenses_payable";
    static final String OWNER_CAPITAL = "owner_capital";
    static final String OWNER_DRAWINGS = "owner_drawings";
    static final String OPENING_EQUITY = "opening_balance_equity";

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final ReportRepositoryPort reports;
    private final LedgerRepositoryPort ledger;
    private final FirmRepositoryPort firms;
    private final AppProperties properties;
    private final Clock clock;

    Books(ReportRepositoryPort reports, LedgerRepositoryPort ledger, FirmRepositoryPort firms, AppProperties properties,
          Clock clock) {
        this.reports = reports;
        this.ledger = ledger;
        this.firms = firms;
        this.properties = properties;
        this.clock = clock;
    }

    LocalDate today() {
        return BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
    }

    LocalDate goLive(long firmId) {
        return firms.findFirm(firmId).map(Firm::getGoLiveDate)
                .orElseThrow(() -> new IllegalStateException("Firm " + firmId + " is missing"));
    }

    /** The period asked for: from the go-live date and to today when left out; {@code from} not after {@code to}. */
    Period period(long firmId, LocalDate from, LocalDate to) {
        LocalDate start = from == null ? goLive(firmId) : from;
        LocalDate end = to == null ? today() : to;
        if (start.isAfter(end)) {
            throw ApiException.invalid(List.of(new FieldViolation("from", FieldErrorCode.OUT_OF_RANGE,
                    "The start date cannot be after the end date.")));
        }
        return new Period(start, end);
    }

    record Period(LocalDate from, LocalDate to) {
    }

    // ---- profit -----------------------------------------------------------------

    ProfitReportResult profit(long firmId, LocalDate from, LocalDate to) {
        List<AccountTotal> totals = reports.accountTotals(firmId, from, to);
        Map<Long, LedgerAccount> accounts = accounts(firmId, totals);
        Map<Long, ExpenseCategory> categories = ledger.findCategories(firmId).stream()
                .filter(c -> c.getLedgerAccountId() != null)
                .collect(Collectors.toMap(ExpenseCategory::getLedgerAccountId, Function.identity()));

        Map<String, BigDecimal> byKey = new HashMap<>();
        BigDecimal otherIncome = ZERO;
        Map<Long, BigDecimal> expenseByAccount = new HashMap<>();
        for (AccountTotal t : totals) {
            LedgerAccount a = accounts.get(t.ledgerAccountId());
            if (a == null || (a.getAccountType() != AccountType.INCOME && a.getAccountType() != AccountType.EXPENSE)) {
                continue;
            }
            // Income is a credit balance, an expense a debit balance.
            BigDecimal amount = a.getAccountType() == AccountType.INCOME ? t.net().negate() : t.net();
            String key = a.getSystemKey();
            if (key != null && PROFIT_KEYS.contains(key)) {
                byKey.merge(key, amount, BigDecimal::add);
            } else if (a.getAccountType() == AccountType.INCOME) {
                otherIncome = otherIncome.add(amount);
            } else {
                expenseByAccount.merge(a.getId(), amount, BigDecimal::add);
            }
        }

        List<ProfitReportResult.CategoryAmount> lines = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> e : expenseByAccount.entrySet()) {
            if (e.getValue().signum() == 0) {
                continue;
            }
            ExpenseCategory c = categories.get(e.getKey());
            lines.add(c != null
                    ? new ProfitReportResult.CategoryAmount(c.getPublicId(), c.getNameEn(), c.getNameHi(), c.getSystemKey(), e.getValue())
                    : new ProfitReportResult.CategoryAmount(null, accounts.get(e.getKey()).getNameEn(), null, null, e.getValue()));
        }
        lines.sort(Comparator.comparing(ProfitReportResult.CategoryAmount::amount).reversed());

        BigDecimal gross = get(byKey, SALES);
        BigDecimal saleDeductions = get(byKey, SALE_DEDUCTIONS);
        BigDecimal netSales = gross.subtract(saleDeductions);
        BigDecimal cogs = get(byKey, COST_OF_GOODS);
        BigDecimal farmerDeductions = get(byKey, FARMER_DEDUCTIONS);
        BigDecimal approved = get(byKey, APPROVED_DEDUCTIONS);
        BigDecimal expenses = expenseByAccount.values().stream().reduce(ZERO, BigDecimal::add);
        BigDecimal gain = get(byKey, STOCK_GAIN);
        BigDecimal loss = get(byKey, STOCK_LOSS);
        BigDecimal profit = netSales.subtract(cogs).add(farmerDeductions).add(approved).subtract(expenses).add(gain).subtract(loss)
                .add(otherIncome);
        long saleCount = reports.saleTotals(firmId, from, to).count();
        return new ProfitReportResult(from, to, gross, saleDeductions, netSales, cogs, farmerDeductions, approved, expenses, gain,
                loss, otherIncome, profit, saleCount, lines);
    }

    private static final Set<String> PROFIT_KEYS = Set.of(SALES, SALE_DEDUCTIONS, COST_OF_GOODS, FARMER_DEDUCTIONS,
            APPROVED_DEDUCTIONS, STOCK_GAIN, STOCK_LOSS);

    // ---- position ---------------------------------------------------------------

    /**
     * Balances on every entry up to {@code asOf}. Party accounts are split party by party: a farmer the firm
     * owes is a payable, a farmer who owes the firm an advance (an asset); clients the other way round.
     */
    Position position(long firmId, LocalDate asOf) {
        List<AccountTotal> totals = reports.accountTotals(firmId, null, asOf);
        Map<Long, LedgerAccount> accounts = accounts(firmId, totals);
        Long farmerPayable = systemId(firmId, JournalPoster.FARMER_PAYABLE);
        Long clientReceivable = systemId(firmId, JournalPoster.CLIENT_RECEIVABLE);

        Map<Long, BigDecimal> balance = new HashMap<>();          // per ledger account: debit - credit
        Map<Long, BigDecimal> farmerBalance = new HashMap<>();    // per party: what the firm owes (credit - debit)
        Map<Long, BigDecimal> clientBalance = new HashMap<>();    // per party: what the client owes (debit - credit)
        BigDecimal income = ZERO;
        for (AccountTotal t : totals) {
            balance.merge(t.ledgerAccountId(), t.net(), BigDecimal::add);
            if (farmerPayable != null && t.ledgerAccountId() == farmerPayable) {
                farmerBalance.merge(t.partyId() == null ? -1L : t.partyId(), t.net().negate(), BigDecimal::add);
            } else if (clientReceivable != null && t.ledgerAccountId() == clientReceivable) {
                clientBalance.merge(t.partyId() == null ? -1L : t.partyId(), t.net(), BigDecimal::add);
            }
            LedgerAccount a = accounts.get(t.ledgerAccountId());
            if (a != null && (a.getAccountType() == AccountType.INCOME || a.getAccountType() == AccountType.EXPENSE)) {
                income = income.subtract(t.net());
            }
        }

        List<MoneyAccount> moneyAccounts = ledger.findMoneyAccounts(firmId);
        List<FinancialOverviewResult.Cash> cash = new ArrayList<>();
        BigDecimal cashTotal = ZERO;
        for (MoneyAccount m : moneyAccounts) {
            BigDecimal b = balance.getOrDefault(m.getLedgerAccountId(), ZERO);
            cashTotal = cashTotal.add(b);
            cash.add(new FinancialOverviewResult.Cash(m.getPublicId(), m.getName(), m.getType(), b));
        }
        return new Position(asOf, cash, cashTotal,
                byKey(firmId, balance, STOCK), byKey(firmId, balance, IN_TRANSIT),
                positives(clientBalance), positives(negated(farmerBalance)),
                positives(farmerBalance), positives(negated(clientBalance)),
                byKey(firmId, balance, EXPENSES_PAYABLE).negate(),
                byKey(firmId, balance, OPENING_EQUITY).negate(), byKey(firmId, balance, OWNER_CAPITAL).negate(),
                byKey(firmId, balance, OWNER_DRAWINGS), income);
    }

    /**
     * @param ownerWithdrawn positive: what the owner took out
     */
    record Position(LocalDate asOf, List<FinancialOverviewResult.Cash> cash, BigDecimal cashTotal, BigDecimal stockValue,
                    BigDecimal notReceivedValue, BigDecimal clientReceivables, BigDecimal farmerAdvances,
                    BigDecimal farmerPayables, BigDecimal clientAdvances, BigDecimal unpaidExpenses, BigDecimal openingNet,
                    BigDecimal ownerAdded, BigDecimal ownerWithdrawn, BigDecimal profitToDate) {

        BigDecimal assets() {
            return cashTotal.add(stockValue).add(notReceivedValue).add(clientReceivables).add(farmerAdvances);
        }

        BigDecimal liabilities() {
            return farmerPayables.add(clientAdvances).add(unpaidExpenses);
        }

        BigDecimal ownerSide() {
            return openingNet.add(ownerAdded).subtract(ownerWithdrawn).add(profitToDate);
        }
    }

    // ---- shared -----------------------------------------------------------------

    private Map<Long, LedgerAccount> accounts(long firmId, List<AccountTotal> totals) {
        Set<Long> ids = new HashSet<>();
        totals.forEach(t -> ids.add(t.ledgerAccountId()));
        return ids.isEmpty() ? Map.of()
                : ledger.findAccounts(firmId, ids).stream().collect(Collectors.toMap(LedgerAccount::getId, Function.identity()));
    }

    private BigDecimal byKey(long firmId, Map<Long, BigDecimal> balance, String key) {
        Long id = systemId(firmId, key);
        return id == null ? ZERO : balance.getOrDefault(id, ZERO);
    }

    private Long systemId(long firmId, String key) {
        return ledger.findSystemAccount(firmId, key).map(LedgerAccount::getId).orElse(null);
    }

    private static BigDecimal get(Map<String, BigDecimal> byKey, String key) {
        return byKey.getOrDefault(key, ZERO);
    }

    private static Map<Long, BigDecimal> negated(Map<Long, BigDecimal> values) {
        Map<Long, BigDecimal> out = new HashMap<>();
        values.forEach((k, v) -> out.put(k, v.negate()));
        return out;
    }

    private static BigDecimal positives(Map<Long, BigDecimal> values) {
        return values.values().stream().filter(v -> v.signum() > 0).reduce(ZERO, BigDecimal::add);
    }
}
