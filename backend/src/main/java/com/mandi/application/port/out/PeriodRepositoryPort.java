package com.mandi.application.port.out;

import java.time.LocalDate;
import java.util.List;

import com.mandi.domain.entity.period.FinancialYearClosure;
import com.mandi.domain.entity.period.LockEvent;

/** Lock history and closed financial years (db/migration/V1_12__period.sql). The lock date itself is firms.lock_date. */
public interface PeriodRepositoryPort {

    LockEvent saveLockEvent(LockEvent event);

    /** Every lock, unlock and year close of the firm, newest first. */
    List<LockEvent> findLockEvents(long firmId);

    FinancialYearClosure saveClosure(FinancialYearClosure closure);

    List<FinancialYearClosure> findClosures(long firmId);

    /** A record dated in this closed year was created or cancelled after an unlock (Data Model 9.3). */
    void markChangedAfterClose(long firmId, String financialYear);

    /** What is still open between two dates (inclusive): shown before closing a year, never blocking. */
    OpenItemsView countOpenItems(long firmId, LocalDate from, LocalDate to);
}
