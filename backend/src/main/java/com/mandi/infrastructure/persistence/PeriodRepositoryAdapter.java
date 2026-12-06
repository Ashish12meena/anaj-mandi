package com.mandi.infrastructure.persistence;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.OpenItemsView;
import com.mandi.application.port.out.PeriodRepositoryPort;
import com.mandi.domain.entity.period.FinancialYearClosure;
import com.mandi.domain.entity.period.LockEvent;
import com.mandi.domain.enums.AdjustmentRequestStatus;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.StockStatus;
import com.mandi.infrastructure.persistence.jpa.FinancialYearClosureCommandRepository;
import com.mandi.infrastructure.persistence.jpa.LockEventCommandRepository;
import com.mandi.infrastructure.persistence.jpa.PeriodQueryRepository;

@Component
class PeriodRepositoryAdapter implements PeriodRepositoryPort {

    private final LockEventCommandRepository events;
    private final FinancialYearClosureCommandRepository closures;
    private final PeriodQueryRepository queries;

    PeriodRepositoryAdapter(LockEventCommandRepository events, FinancialYearClosureCommandRepository closures,
                            PeriodQueryRepository queries) {
        this.events = events;
        this.closures = closures;
        this.queries = queries;
    }

    @Override
    public LockEvent saveLockEvent(LockEvent event) {
        return events.save(event);
    }

    @Override
    public List<LockEvent> findLockEvents(long firmId) {
        return queries.findEvents(firmId);
    }

    @Override
    public FinancialYearClosure saveClosure(FinancialYearClosure closure) {
        return closures.saveAndFlush(closure);
    }

    @Override
    public List<FinancialYearClosure> findClosures(long firmId) {
        return queries.findClosures(firmId);
    }

    @Override
    public void markChangedAfterClose(long firmId, String financialYear) {
        closures.markChangedAfterClose(firmId, financialYear);
    }

    @Override
    public OpenItemsView countOpenItems(long firmId, LocalDate from, LocalDate to) {
        long drafts = queries.countPurchases(firmId, DocumentStatus.DRAFT, from, to)
                + queries.countSales(firmId, DocumentStatus.DRAFT, from, to);
        return new OpenItemsView(drafts,
                queries.countAdjustmentRequests(firmId, AdjustmentRequestStatus.PENDING, from, to),
                queries.countPurchasesAwaitingStock(firmId, DocumentStatus.CONFIRMED, StockStatus.RECEIVED, from, to));
    }
}
