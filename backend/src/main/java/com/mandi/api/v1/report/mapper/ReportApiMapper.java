package com.mandi.api.v1.report.mapper;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.report.dto.ChargesReportResponse;
import com.mandi.api.v1.report.dto.DashboardResponse;
import com.mandi.api.v1.report.dto.ExpensesByCategoryReportResponse;
import com.mandi.api.v1.report.dto.FinancialOverviewResponse;
import com.mandi.api.v1.report.dto.ProfitReportResponse;
import com.mandi.api.v1.report.dto.SaleMarginsReportResponse;
import com.mandi.application.port.in.dto.ChargesReportResult;
import com.mandi.application.port.in.dto.DashboardResult;
import com.mandi.application.port.in.dto.ExpensesByCategoryReportResult;
import com.mandi.application.port.in.dto.FinancialOverviewResult;
import com.mandi.application.port.in.dto.ProfitReportResult;
import com.mandi.application.port.in.dto.SaleMarginsReportResult;

@Component
public class ReportApiMapper {

    public ProfitReportResponse toResponse(ProfitReportResult r) {
        return new ProfitReportResponse(r.from(), r.to(), text(r.grossSales()), text(r.saleDeductions()), text(r.netSales()),
                text(r.costOfGoods()), text(r.farmerDeductions()), text(r.approvedDeductions()), text(r.expenses()),
                text(r.stockGain()), text(r.stockLoss()), text(r.otherIncome()), text(r.profit()), r.saleCount(),
                r.expensesByCategory().stream().map(c -> new ProfitReportResponse.Category(c.id(), c.nameEn(), c.nameHi(),
                        c.systemKey(), text(c.amount()))).toList());
    }

    public SaleMarginsReportResponse toResponse(SaleMarginsReportResult r) {
        return new SaleMarginsReportResponse(r.from(), r.to(), r.rows().stream().map(s -> new SaleMarginsReportResponse.Row(s.id(),
                s.saleNo(), s.saleDate(), s.client(), s.cropNameEn(), s.cropNameHi(), text(s.quantityKg()), text(s.netReceivable()),
                text(s.costOfGoods()), text(s.firmCharges()), text(s.margin()))).toList(),
                text(r.netReceivable()), text(r.costOfGoods()), text(r.firmCharges()), text(r.margin()));
    }

    public ChargesReportResponse toResponse(ChargesReportResult r) {
        return new ChargesReportResponse(r.from(), r.to(), r.sale() ? "SALE" : "PURCHASE", r.rows().stream()
                .map(c -> new ChargesReportResponse.Row(c.nameEn(), c.nameHi(), c.treatment(), c.oneOff(), c.count(), text(c.amount())))
                .toList());
    }

    public ExpensesByCategoryReportResponse toResponse(ExpensesByCategoryReportResult r) {
        return new ExpensesByCategoryReportResponse(r.from(), r.to(), r.rows().stream()
                .map(c -> new ExpensesByCategoryReportResponse.Row(c.categoryId(), c.nameEn(), c.nameHi(), c.systemKey(), c.count(),
                        text(c.paid()), text(c.unpaid()), text(c.fromBills())))
                .toList());
    }

    public FinancialOverviewResponse toResponse(FinancialOverviewResult r) {
        return new FinancialOverviewResponse(r.asOf(), r.goLiveDate(),
                r.cash().stream().map(c -> new FinancialOverviewResponse.Cash(c.id(), c.name(), c.type(), text(c.balance()))).toList(),
                text(r.cashTotal()), text(r.stockValue()), text(r.notReceivedValue()), text(r.clientReceivables()),
                text(r.farmerAdvances()), text(r.assets()), text(r.farmerPayables()), text(r.clientAdvances()),
                text(r.unpaidExpenses()), text(r.liabilities()), text(r.openingNet()), text(r.ownerAdded()),
                text(r.ownerWithdrawn()), text(r.profitToDate()), text(r.ownerSide()));
    }

    public DashboardResponse toResponse(DashboardResult r) {
        return new DashboardResponse(r.today(), totals(r.purchasesToday()), totals(r.salesToday()),
                text(r.farmerPayables()), text(r.farmerAdvances()), text(r.clientReceivables()), text(r.clientAdvances()),
                r.stock().stream().map(s -> new DashboardResponse.Stock(s.cropId(), s.nameEn(), s.nameHi(), text(s.quantityKg()),
                        text(s.value()))).toList(),
                text(r.notReceivedValue()),
                r.accounts().stream().map(a -> new DashboardResponse.Account(a.id(), a.name(), text(a.balance()))).toList(),
                text(r.totalMoney()), r.unpaidExpenseCount(), text(r.unpaidExpenses()), r.pendingDeductionCount(),
                text(r.pendingDeductions()),
                r.recent().stream().map(x -> new DashboardResponse.Recent(x.kind(), x.id(), x.date(), x.number(), x.partyId(), x.party(),
                        text(x.amount()))).toList());
    }

    private static DashboardResponse.Totals totals(DashboardResult.Totals t) {
        return t == null ? null : new DashboardResponse.Totals(t.count(), text(t.weightKg()), text(t.amount()));
    }

    private static String text(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }
}
