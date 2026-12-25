package com.mandi.api.v1.report;

import java.time.LocalDate;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.report.dto.ChargesReportResponse;
import com.mandi.api.v1.report.dto.DashboardResponse;
import com.mandi.api.v1.report.dto.ExpensesByCategoryReportResponse;
import com.mandi.api.v1.report.dto.FinancialOverviewResponse;
import com.mandi.api.v1.report.dto.ProfitReportResponse;
import com.mandi.api.v1.report.dto.SaleMarginsReportResponse;
import com.mandi.api.v1.report.mapper.ReportApiMapper;
import com.mandi.application.port.in.GetChargesReportUseCase;
import com.mandi.application.port.in.GetDashboardUseCase;
import com.mandi.application.port.in.GetExpensesByCategoryReportUseCase;
import com.mandi.application.port.in.GetFinancialOverviewUseCase;
import com.mandi.application.port.in.GetProfitReportUseCase;
import com.mandi.application.port.in.GetSaleMarginsReportUseCase;
import com.mandi.application.port.in.dto.ChargesReportQuery;
import com.mandi.application.port.in.dto.DashboardQuery;
import com.mandi.application.port.in.dto.FinancialOverviewQuery;
import com.mandi.application.port.in.dto.ReportPeriodQuery;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Reports, the financial overview and the dashboard of the active firm (PRD 17.3, 19).
 * Each action needs its permission. Report periods default to the go-live date through today.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Reports")
public class ReportController {

    private final GetProfitReportUseCase profit;
    private final GetSaleMarginsReportUseCase margins;
    private final GetChargesReportUseCase charges;
    private final GetExpensesByCategoryReportUseCase expenses;
    private final GetFinancialOverviewUseCase overview;
    private final GetDashboardUseCase dashboard;
    private final SessionAuth session;
    private final ReportApiMapper mapper;

    public ReportController(GetProfitReportUseCase profit, GetSaleMarginsReportUseCase margins, GetChargesReportUseCase charges,
                            GetExpensesByCategoryReportUseCase expenses, GetFinancialOverviewUseCase overview,
                            GetDashboardUseCase dashboard, SessionAuth session, ReportApiMapper mapper) {
        this.profit = profit;
        this.margins = margins;
        this.charges = charges;
        this.expenses = expenses;
        this.overview = overview;
        this.dashboard = dashboard;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping("/reports/profit")
    @Operation(summary = "Profit for a period, from the books")
    public ResponseEntity<ApiEnvelope<ProfitReportResponse>> profit(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(profit.profit(new ReportPeriodQuery(session.activeFirmId(http), userId, from, to))));
    }

    @GetMapping("/reports/sale-margins")
    @Operation(summary = "Margin per confirmed sale in a period")
    public ResponseEntity<ApiEnvelope<SaleMarginsReportResponse>> saleMargins(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(margins.saleMargins(new ReportPeriodQuery(session.activeFirmId(http), userId, from, to))));
    }

    @GetMapping("/reports/charges")
    @Operation(summary = "Purchase or sale charges in a period, by charge and treatment")
    public ResponseEntity<ApiEnvelope<ChargesReportResponse>> charges(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "PURCHASE") Side side, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(charges.charges(new ChargesReportQuery(session.activeFirmId(http), userId, from, to,
                side == Side.SALE))));
    }

    @GetMapping("/reports/expenses-by-category")
    @Operation(summary = "Expenses in a period by category, paid and unpaid")
    public ResponseEntity<ApiEnvelope<ExpensesByCategoryReportResponse>> expensesByCategory(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(expenses.expensesByCategory(new ReportPeriodQuery(session.activeFirmId(http), userId,
                from, to))));
    }

    @GetMapping("/financial-overview")
    @Operation(summary = "The firm's position on a date, from the books")
    public ResponseEntity<ApiEnvelope<FinancialOverviewResponse>> overview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(overview.get(new FinancialOverviewQuery(session.activeFirmId(http), userId, asOf))));
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Today's figures, each kept separate")
    public ResponseEntity<ApiEnvelope<DashboardResponse>> dashboard(HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(dashboard.get(new DashboardQuery(session.activeFirmId(http), userId))));
    }

    /** Which bills a charges report reads. */
    public enum Side { PURCHASE, SALE }
}
