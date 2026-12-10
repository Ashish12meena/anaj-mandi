package com.mandi.application.service.report;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.GetDashboardUseCase;
import com.mandi.application.port.in.dto.DashboardQuery;
import com.mandi.application.port.in.dto.DashboardResult;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.DeductionPage;
import com.mandi.application.port.out.DeductionRepositoryPort;
import com.mandi.application.port.out.DeductionSearchCriteria;
import com.mandi.application.port.out.ExpensePage;
import com.mandi.application.port.out.ExpenseSearchCriteria;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.ReportRepositoryPort;
import com.mandi.application.port.out.StockRecordRepositoryPort;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.entity.stock.StockBalance;
import com.mandi.domain.enums.ExpensePaymentStatus;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.RecordStatus;

/**
 * Today's figures (PRD 19.1), each from where it is kept: today's confirmed purchases and sales, the
 * balances of the books (farmers, clients, cash and bank), the godowns' stock, unpaid expenses, pending
 * deductions and the latest records. Any member reads it.
 */
@Service
class DashboardService implements GetDashboardUseCase {

    static final int RECENT = 8;

    private final Books books;
    private final ReportRepositoryPort reports;
    private final StockRecordRepositoryPort stock;
    private final CropRepositoryPort crops;
    private final LedgerRepositoryPort ledger;
    private final MoneyRepositoryPort money;
    private final DeductionRepositoryPort deductions;
    private final PartyRepositoryPort parties;
    private final FirmAccess access;

    DashboardService(Books books, ReportRepositoryPort reports, StockRecordRepositoryPort stock, CropRepositoryPort crops,
                     LedgerRepositoryPort ledger, MoneyRepositoryPort money, DeductionRepositoryPort deductions,
                     PartyRepositoryPort parties, FirmAccess access) {
        this.books = books;
        this.reports = reports;
        this.stock = stock;
        this.crops = crops;
        this.ledger = ledger;
        this.money = money;
        this.deductions = deductions;
        this.parties = parties;
        this.access = access;
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardResult get(DashboardQuery q) {
        long firmId = q.firmId();
        MembershipRole role = access.roleOf(firmId, q.actorUserId());
        LocalDate today = books.today();
        ReportRepositoryPort.DocumentTotals bought = reports.purchaseTotals(firmId, today, today);
        ReportRepositoryPort.DocumentTotals sold = reports.saleTotals(firmId, today, today);
        Books.Position p = books.position(firmId, today);

        Map<Long, MoneyAccount> active = ledger.findMoneyAccounts(firmId).stream().filter(MoneyAccount::isActive)
                .collect(Collectors.toMap(MoneyAccount::getId, Function.identity()));
        List<DashboardResult.Account> accounts = p.cash().stream()
                .filter(c -> active.values().stream().anyMatch(a -> a.getPublicId().equals(c.id())))
                .map(c -> new DashboardResult.Account(c.id(), c.name(), c.balance())).toList();

        ExpensePage unpaid = money.searchExpenses(firmId, new ExpenseSearchCriteria(null, null, null, null, null,
                ExpensePaymentStatus.UNPAID, RecordStatus.ACTIVE, 0, 1));
        DeductionPage pending = deductions.search(firmId, new DeductionSearchCriteria(null, null, null, null, null, null, 0, 1));

        return new DashboardResult(role, today, totals(bought), totals(sold), p.farmerPayables(), p.farmerAdvances(),
                p.clientReceivables(), p.clientAdvances(), stock(firmId), p.notReceivedValue(), accounts, p.cashTotal(),
                unpaid.unpaidCount(), unpaid.unpaidAmount(), pending.pendingCount(), pending.pendingAmount(), recent(firmId));
    }

    private static DashboardResult.Totals totals(ReportRepositoryPort.DocumentTotals t) {
        return new DashboardResult.Totals(t.count(), t.weightKg(), t.amount());
    }

    /** What all godowns hold, per crop, by crop name. */
    private List<DashboardResult.Stock> stock(long firmId) {
        Map<Long, BigDecimal[]> byCrop = new LinkedHashMap<>();
        for (StockBalance b : stock.findHoldings(firmId, null, null)) {
            if (b.getQuantityKg().signum() == 0 && b.getTotalValue().signum() == 0) {
                continue;
            }
            byCrop.merge(b.getCropId(), new BigDecimal[] {b.getQuantityKg(), b.getTotalValue()},
                    (x, y) -> new BigDecimal[] {x[0].add(y[0]), x[1].add(y[1])});
        }
        if (byCrop.isEmpty()) {
            return List.of();
        }
        Map<Long, Crop> names = crops.findAllById(byCrop.keySet()).stream().collect(Collectors.toMap(Crop::getId, Function.identity()));
        return byCrop.entrySet().stream().map(e -> {
            Crop c = names.get(e.getKey());
            return new DashboardResult.Stock(c == null ? null : c.getPublicId(), c == null ? null : c.getNameEn(),
                    c == null ? null : c.getNameHi(), e.getValue()[0], e.getValue()[1].setScale(2, java.math.RoundingMode.HALF_UP));
        }).sorted(Comparator.comparing(DashboardResult.Stock::nameEn, Comparator.nullsLast(Comparator.naturalOrder()))).toList();
    }

    /** The latest of each kind, merged by when they were entered, newest first. */
    private List<DashboardResult.Recent> recent(long firmId) {
        List<Purchase> purchases = reports.latestPurchases(firmId, RECENT);
        List<Sale> sales = reports.latestSales(firmId, RECENT);
        List<Payment> payments = reports.latestPartyMoney(firmId, RECENT);
        List<Expense> expenses = reports.latestExpenses(firmId, RECENT);
        Set<Long> partyIds = new HashSet<>();
        purchases.forEach(x -> partyIds.add(x.getFarmerId()));
        sales.forEach(x -> partyIds.add(x.getClientId()));
        payments.forEach(x -> partyIds.add(x.getPartyId()));
        partyIds.remove(null);
        Map<Long, Party> names = partyIds.isEmpty() ? Map.of()
                : parties.findAllById(firmId, partyIds).stream().collect(Collectors.toMap(Party::getId, Function.identity()));

        List<DashboardResult.Recent> all = new ArrayList<>();
        for (Purchase x : purchases) {
            all.add(recent(DashboardResult.Kind.PURCHASE, x.getPublicId(), x.getPurchaseDate(), x.getPurchaseNo(),
                    names.get(x.getFarmerId()), x.getNetPayable(), x.getConfirmedAt()));
        }
        for (Sale x : sales) {
            all.add(recent(DashboardResult.Kind.SALE, x.getPublicId(), x.getSaleDate(), x.getSaleNo(), names.get(x.getClientId()),
                    x.getNetReceivable(), x.getConfirmedAt()));
        }
        for (Payment x : payments) {
            all.add(recent(x.getKind() == PaymentKind.FARMER_PAYMENT ? DashboardResult.Kind.FARMER_PAYMENT
                    : DashboardResult.Kind.CLIENT_RECEIPT, x.getPublicId(), x.getPaymentDate(), x.getVoucherNo(),
                    names.get(x.getPartyId()), x.getAmount(), x.getCreatedAt()));
        }
        for (Expense x : expenses) {
            all.add(new DashboardResult.Recent(DashboardResult.Kind.EXPENSE, x.getPublicId(), x.getExpenseDate(), x.getVoucherNo(),
                    null, x.getPayeeName(), x.getAmount(), x.getCreatedAt()));
        }
        return all.stream()
                .sorted(Comparator.comparing(DashboardResult.Recent::at, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(RECENT).toList();
    }

    private static DashboardResult.Recent recent(DashboardResult.Kind kind, java.util.UUID id, LocalDate date, String number,
                                                 Party party, BigDecimal amount, Instant at) {
        return new DashboardResult.Recent(kind, id, date, number, party == null ? null : party.getPublicId(),
                party == null ? null : party.getName(), amount, at);
    }
}
