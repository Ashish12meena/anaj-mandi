package com.mandi.application.service.period;

import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.PeriodRepositoryPort;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.domain.policy.RuleDates;

/**
 * The one place that says whether a date is locked (Data Model 9.1). Every write of a dated record
 * calls {@link #requireOpen} with the record's business date before it changes anything, and
 * {@link #recordedChange} after creating or cancelling it. Call both inside the write's transaction.
 */
@Service
public class PeriodGuard {

    private final FirmRepositoryPort firms;
    private final PeriodRepositoryPort periods;

    PeriodGuard(FirmRepositoryPort firms, PeriodRepositoryPort periods) {
        this.firms = firms;
        this.periods = periods;
    }

    /** DATE_LOCKED when {@code date} is on or before the firm's lock date. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void requireOpen(long firmId, LocalDate date) {
        if (isLocked(firmId, date)) {
            throw ApiException.of(MandiErrorCode.DATE_LOCKED);
        }
    }

    /** Whether {@code date} is on or before the firm's lock date; for callers that refuse with their own code. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean isLocked(long firmId, LocalDate date) {
        return RuleDates.locked(lockDate(firmId), date);
    }

    /** {@code from}, or the day after the lock date when {@code from} is locked. */
    @Transactional(propagation = Propagation.MANDATORY)
    public LocalDate firstOpenDate(long firmId, LocalDate from) {
        LocalDate lockDate = lockDate(firmId);
        return RuleDates.locked(lockDate, from) ? lockDate.plusDays(1) : from;
    }

    /**
     * A record dated {@code date} was created or cancelled. If its financial year is closed (possible
     * only after an unlock), that year's reports show "changed after closing" (Data Model 9.3).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordedChange(long firmId, LocalDate date) {
        periods.markChangedAfterClose(firmId, BusinessCalendar.financialYearOf(date));
    }

    private LocalDate lockDate(long firmId) {
        return firms.findFirm(firmId).map(Firm::getLockDate).orElse(null);
    }
}
