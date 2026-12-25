package com.mandi.application.service.report;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.GetChargesReportUseCase;
import com.mandi.application.port.in.GetExpensesByCategoryReportUseCase;
import com.mandi.application.port.in.GetProfitReportUseCase;
import com.mandi.application.port.in.GetSaleMarginsReportUseCase;
import com.mandi.application.port.in.dto.ChargesReportQuery;
import com.mandi.application.port.in.dto.ChargesReportResult;
import com.mandi.application.port.in.dto.ExpensesByCategoryReportResult;
import com.mandi.application.port.in.dto.ProfitReportResult;
import com.mandi.application.port.in.dto.ReportPeriodQuery;
import com.mandi.application.port.in.dto.SaleMarginsReportResult;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.ReportRepositoryPort;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.enums.Permission;

/** The period reports (PRD 17.3, 19.2, 19.4, 19.5). Each action needs its permission. */
@Service
class ReportService implements GetProfitReportUseCase, GetSaleMarginsReportUseCase, GetChargesReportUseCase,
        GetExpensesByCategoryReportUseCase {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final Books books;
    private final ReportRepositoryPort reports;
    private final PartyRepositoryPort parties;
    private final CropRepositoryPort crops;
    private final LedgerRepositoryPort ledger;
    private final FirmAccess access;

    ReportService(Books books, ReportRepositoryPort reports, PartyRepositoryPort parties, CropRepositoryPort crops,
                  LedgerRepositoryPort ledger, FirmAccess access) {
        this.books = books;
        this.reports = reports;
        this.parties = parties;
        this.crops = crops;
        this.ledger = ledger;
        this.access = access;
    }

    @Override
    @Transactional(readOnly = true)
    public ProfitReportResult profit(ReportPeriodQuery q) {
        access.require(q.firmId(), q.actorUserId(), Permission.REPORT_PROFIT);
        Books.Period p = books.period(q.firmId(), q.from(), q.to());
        return books.profit(q.firmId(), p.from(), p.to());
    }

    @Override
    @Transactional(readOnly = true)
    public SaleMarginsReportResult saleMargins(ReportPeriodQuery q) {
        long firmId = q.firmId();
        access.require(firmId, q.actorUserId(), Permission.REPORT_PROFIT);
        Books.Period p = books.period(firmId, q.from(), q.to());
        List<Sale> sales = reports.confirmedSales(firmId, p.from(), p.to());
        Set<Long> clientIds = new HashSet<>();
        Set<Long> cropIds = new HashSet<>();
        sales.forEach(s -> {
            clientIds.add(s.getClientId());
            cropIds.add(s.getCropId());
        });
        Map<Long, Party> clients = clientIds.isEmpty() ? Map.of()
                : parties.findAllById(firmId, clientIds).stream().collect(Collectors.toMap(Party::getId, Function.identity()));
        Map<Long, Crop> cropsById = cropIds.isEmpty() ? Map.of()
                : crops.findAllById(cropIds).stream().collect(Collectors.toMap(Crop::getId, Function.identity()));

        BigDecimal net = ZERO;
        BigDecimal cogs = ZERO;
        BigDecimal firm = ZERO;
        BigDecimal margin = ZERO;
        List<SaleMarginsReportResult.Row> rows = new java.util.ArrayList<>();
        for (Sale s : sales) {
            Party c = clients.get(s.getClientId());
            Crop crop = cropsById.get(s.getCropId());
            BigDecimal firmCharges = orZero(s.getFirmChargesTotal());
            rows.add(new SaleMarginsReportResult.Row(s.getPublicId(), s.getSaleNo(), s.getSaleDate(), c == null ? null : c.getName(),
                    crop == null ? null : crop.getNameEn(), crop == null ? null : crop.getNameHi(), s.getQuantityKg(),
                    orZero(s.getNetReceivable()), orZero(s.getCostOfGoods()), firmCharges, orZero(s.getMargin())));
            net = net.add(orZero(s.getNetReceivable()));
            cogs = cogs.add(orZero(s.getCostOfGoods()));
            firm = firm.add(firmCharges);
            margin = margin.add(orZero(s.getMargin()));
        }
        return new SaleMarginsReportResult(p.from(), p.to(), rows, net, cogs, firm, margin);
    }

    @Override
    @Transactional(readOnly = true)
    public ChargesReportResult charges(ChargesReportQuery q) {
        long firmId = q.firmId();
        access.require(firmId, q.actorUserId(), Permission.REPORT_PROFIT);
        Books.Period p = books.period(firmId, q.from(), q.to());
        List<ReportRepositoryPort.ChargeTotal> totals = q.sale()
                ? reports.saleCharges(firmId, p.from(), p.to()) : reports.purchaseCharges(firmId, p.from(), p.to());
        List<ChargesReportResult.Row> rows = totals.stream()
                .map(t -> new ChargesReportResult.Row(t.nameEn(), t.nameHi(), t.treatment(), t.chargeRuleId() == null, t.count(),
                        t.amount()))
                .sorted(Comparator.comparing(ChargesReportResult.Row::amount).reversed()
                        .thenComparing(ChargesReportResult.Row::nameEn))
                .toList();
        return new ChargesReportResult(p.from(), p.to(), q.sale(), rows);
    }

    @Override
    @Transactional(readOnly = true)
    public ExpensesByCategoryReportResult expensesByCategory(ReportPeriodQuery q) {
        long firmId = q.firmId();
        access.require(firmId, q.actorUserId(), Permission.REPORT_PROFIT);
        Books.Period p = books.period(firmId, q.from(), q.to());
        Map<Long, ExpenseCategory> categories = ledger.findCategories(firmId).stream()
                .collect(Collectors.toMap(ExpenseCategory::getId, Function.identity()));
        List<ExpensesByCategoryReportResult.Row> rows = reports.expenseTotals(firmId, p.from(), p.to()).stream()
                .map(t -> {
                    ExpenseCategory c = categories.get(t.categoryId());
                    return new ExpensesByCategoryReportResult.Row(c == null ? null : c.getPublicId(), c == null ? null : c.getNameEn(),
                            c == null ? null : c.getNameHi(), c == null ? null : c.getSystemKey(), t.count(), t.paid(), t.unpaid(),
                            t.fromBills());
                })
                .sorted(Comparator.comparing((ExpensesByCategoryReportResult.Row r) -> r.paid().add(r.unpaid())).reversed())
                .toList();
        return new ExpensesByCategoryReportResult(p.from(), p.to(), rows);
    }

    private static BigDecimal orZero(BigDecimal value) {
        return value == null ? ZERO : value;
    }
}
