package com.mandi.api.v1.period.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.mandi.domain.enums.LockEventType;
import com.mandi.domain.enums.MembershipRole;

/**
 * The lock screen (PRD 20.4).
 *
 * @param today    business date in India: the latest possible lock date
 * @param lockDate books locked up to this date (inclusive); null = nothing locked
 * @param years    financial years from the go-live year to the current one, oldest first
 * @param history  locks, unlocks and year closes, newest first
 */
public record LockStatusResponse(MembershipRole myRole, LocalDate today, LocalDate goLiveDate, LocalDate lockDate,
                                 List<YearResponse> years, List<ChangeResponse> history) {

    /** @param ended the year is over and can be closed; {@code closedBy} is a name */
    public record YearResponse(String financialYear, LocalDate from, LocalDate to, boolean ended, boolean closed,
                               Instant closedAt, String closedBy, boolean changedAfterClose, OpenItems openItems) {
    }

    /** Shown before closing; they do not block it. */
    public record OpenItems(long drafts, long pendingDeductions, long awaitingStock) {
    }

    /** @param user name of the owner who made the change */
    public record ChangeResponse(LockEventType type, LocalDate oldLockDate, LocalDate newLockDate,
                                 String financialYear, String reason, String user, Instant at) {
    }
}
