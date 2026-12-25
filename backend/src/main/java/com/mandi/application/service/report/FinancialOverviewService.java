package com.mandi.application.service.report;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.GetFinancialOverviewUseCase;
import com.mandi.application.port.in.dto.FinancialOverviewQuery;
import com.mandi.application.port.in.dto.FinancialOverviewResult;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.domain.enums.Permission;

/**
 * The firm's position on a date (PRD 19.6), from the balances of the books up to it. Each action needs its permission.
 * Accounts without a balance on the date are left out of the cash list.
 */
@Service
class FinancialOverviewService implements GetFinancialOverviewUseCase {

    private final Books books;
    private final FirmAccess access;

    FinancialOverviewService(Books books, FirmAccess access) {
        this.books = books;
        this.access = access;
    }

    @Override
    @Transactional(readOnly = true)
    public FinancialOverviewResult get(FinancialOverviewQuery q) {
        long firmId = q.firmId();
        access.require(firmId, q.actorUserId(), Permission.REPORT_FINANCIAL_OVERVIEW);
        LocalDate today = books.today();
        LocalDate asOf = q.asOf() == null ? today : q.asOf();
        if (asOf.isAfter(today)) {
            throw ApiException.invalid(List.of(new FieldViolation("asOf", FieldErrorCode.OUT_OF_RANGE,
                    "The date cannot be later than today.")));
        }
        Books.Position p = books.position(firmId, asOf);
        return new FinancialOverviewResult(asOf, books.goLive(firmId),
                p.cash().stream().filter(c -> c.balance().signum() != 0).toList(), p.cashTotal(), p.stockValue(),
                p.notReceivedValue(), p.clientReceivables(), p.farmerAdvances(), p.assets(), p.farmerPayables(),
                p.clientAdvances(), p.unpaidExpenses(), p.liabilities(), p.openingNet(), p.ownerAdded(), p.ownerWithdrawn(),
                p.profitToDate(), p.ownerSide());
    }
}
