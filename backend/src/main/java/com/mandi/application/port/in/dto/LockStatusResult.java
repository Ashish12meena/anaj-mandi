package com.mandi.application.port.in.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.mandi.domain.enums.LockEventType;
import com.mandi.domain.enums.MembershipRole;

/**
 * The lock screen (PRD 20.4).
 *
 * @param today    the business date (India); the lock date can be at most this
 * @param lockDate books locked up to this date (inclusive); null = nothing locked
 * @param years    every financial year from the go-live year to the current one, oldest first
 * @param history  every lock, unlock and year close, newest first
 */
public record LockStatusResult(MembershipRole myRole, LocalDate today, LocalDate goLiveDate, LocalDate lockDate,
                               List<Year> years, List<Change> history) {

    /**
     * @param ended             the year's last day is before today: it can be closed
     * @param closedBy          name of the owner who closed it; null while open
     * @param changedAfterClose a record dated in the year was created or cancelled after it was closed
     */
    public record Year(String financialYear, LocalDate from, LocalDate to, boolean ended, boolean closed,
                       Instant closedAt, String closedBy, boolean changedAfterClose,
                       long drafts, long pendingDeductions, long awaitingStock) {
    }

    /** One lock, unlock or year close; {@code userName} is the owner who made it. */
    public record Change(LockEventType type, LocalDate oldLockDate, LocalDate newLockDate, String financialYear,
                         String reason, String userName, Instant at) {
    }
}
