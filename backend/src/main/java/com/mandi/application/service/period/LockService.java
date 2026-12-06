package com.mandi.application.service.period;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Month;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CloseYearUseCase;
import com.mandi.application.port.in.GetLockStatusUseCase;
import com.mandi.application.port.in.SetLockDateUseCase;
import com.mandi.application.port.in.dto.CloseYearCommand;
import com.mandi.application.port.in.dto.LockStatusQuery;
import com.mandi.application.port.in.dto.LockStatusResult;
import com.mandi.application.port.in.dto.SetLockDateCommand;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.OpenItemsView;
import com.mandi.application.port.out.PeriodRepositoryPort;
import com.mandi.application.port.out.UserRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.identity.User;
import com.mandi.domain.entity.period.FinancialYearClosure;
import com.mandi.domain.entity.period.LockEvent;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.LockEventType;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * Lock date and financial year closing (PRD 20.4, Data Model 9). Any member sees the lock screen;
 * only an owner locks, unlocks or closes a year.
 *
 * <ul>
 *   <li>The lock date is never later than today (India). Setting the current date again changes nothing.</li>
 *   <li>Moving the lock later is a lock; moving it earlier or removing it is an unlock and needs a reason.</li>
 *   <li>A year closes once it has ended. Closing locks the books up to its last day unless a later lock
 *       date is already set. Open items are shown, never blocking.</li>
 *   <li>Every change writes a {@code lock_events} row and an audit entry. The firm row is locked first,
 *       so two owners changing the lock at once are applied one after the other.</li>
 * </ul>
 */
@Service
class LockService implements GetLockStatusUseCase, SetLockDateUseCase, CloseYearUseCase {

    private static final String ENTITY_FIRM = "firm";
    private static final String ENTITY_CLOSURE = "financial_year_closure";

    private final FirmRepositoryPort firms;
    private final PeriodRepositoryPort periods;
    private final UserRepositoryPort users;
    private final FirmAccess access;
    private final AuditRecorder audit;
    private final AppProperties properties;
    private final Clock clock;

    LockService(FirmRepositoryPort firms, PeriodRepositoryPort periods, UserRepositoryPort users, FirmAccess access,
                AuditRecorder audit, AppProperties properties, Clock clock) {
        this.firms = firms;
        this.periods = periods;
        this.users = users;
        this.access = access;
        this.audit = audit;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public LockStatusResult get(LockStatusQuery query) {
        MembershipRole role = access.roleOf(query.firmId(), query.actorUserId());
        return status(role, firm(query.firmId()));
    }

    @Override
    @Transactional
    public LockStatusResult set(SetLockDateCommand command) {
        Long firmId = command.firmId();
        access.requireOwner(firmId, command.actorUserId());
        Firm firm = firms.lockFirm(firmId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
        LocalDate today = today();
        LocalDate old = firm.getLockDate();
        LocalDate next = command.lockDate();
        if (next != null && next.isAfter(today)) {
            throw ApiException.of(MandiErrorCode.LOCK_DATE_IN_FUTURE);
        }
        if (Objects.equals(old, next)) {
            return status(MembershipRole.OWNER, firm);
        }
        boolean unlock = next == null || (old != null && next.isBefore(old));
        String reason = tidy(command.reason());
        if (unlock && reason == null) {
            throw ApiException.invalid(List.of(new FieldViolation("reason", FieldErrorCode.REQUIRED,
                    "Give a reason for unlocking.")));
        }

        firm.setLockDate(next);
        firms.saveFirm(firm);
        LockEventType type = unlock ? LockEventType.UNLOCK : LockEventType.LOCK;
        periods.saveLockEvent(event(firmId, command.actorUserId(), type, old, next, null, reason));
        audit.record(firmId, command.actorUserId(), ENTITY_FIRM, firmId, unlock ? AuditAction.UNLOCK : AuditAction.LOCK,
                lockDate(old), lockDate(next), reason);
        return status(MembershipRole.OWNER, firm);
    }

    @Override
    @Transactional
    public LockStatusResult close(CloseYearCommand command) {
        Long firmId = command.firmId();
        access.requireOwner(firmId, command.actorUserId());
        Firm firm = firms.lockFirm(firmId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
        LocalDate today = today();
        Span year = years(firm.getGoLiveDate(), today).stream()
                .filter(y -> y.financialYear().equals(command.financialYear()))
                .findFirst()
                .orElseThrow(() -> ApiException.invalid(List.of(new FieldViolation("financialYear",
                        FieldErrorCode.INVALID_VALUE, "Choose a financial year of this firm."))));
        if (!today.isAfter(year.to())) {
            throw ApiException.of(MandiErrorCode.YEAR_NOT_ENDED);
        }
        if (periods.findClosures(firmId).stream().anyMatch(c -> c.getFinancialYear().equals(year.financialYear()))) {
            throw ApiException.of(MandiErrorCode.YEAR_ALREADY_CLOSED);
        }

        FinancialYearClosure closure = new FinancialYearClosure();
        closure.setFirmId(firmId);
        closure.setFinancialYear(year.financialYear());
        closure.setClosedBy(command.actorUserId());
        closure = periods.saveClosure(closure);

        LocalDate old = firm.getLockDate();
        LocalDate next = old == null || old.isBefore(year.to()) ? year.to() : old;
        if (!next.equals(old)) {
            firm.setLockDate(next);
            firms.saveFirm(firm);
        }
        periods.saveLockEvent(event(firmId, command.actorUserId(), LockEventType.YEAR_CLOSE, old, next,
                year.financialYear(), null));
        Map<String, Object> after = lockDate(next);
        after.put("financialYear", year.financialYear());
        audit.record(firmId, command.actorUserId(), ENTITY_CLOSURE, closure.getId(), AuditAction.YEAR_CLOSE,
                lockDate(old), after, null);
        return status(MembershipRole.OWNER, firm);
    }

    // ---- reading ---------------------------------------------------------------

    private LockStatusResult status(MembershipRole role, Firm firm) {
        long firmId = firm.getId();
        LocalDate today = today();
        List<FinancialYearClosure> closures = periods.findClosures(firmId);
        List<LockEvent> events = periods.findLockEvents(firmId);

        Set<Long> userIds = events.stream().map(LockEvent::getUserId).collect(Collectors.toCollection(HashSet::new));
        closures.forEach(c -> userIds.add(c.getClosedBy()));
        Map<Long, String> names = users.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getName));
        Map<String, FinancialYearClosure> closed = closures.stream()
                .collect(Collectors.toMap(FinancialYearClosure::getFinancialYear, Function.identity()));

        List<LockStatusResult.Year> years = years(firm.getGoLiveDate(), today).stream().map(y -> {
            FinancialYearClosure c = closed.get(y.financialYear());
            OpenItemsView open = periods.countOpenItems(firmId, y.from(), y.to());
            return new LockStatusResult.Year(y.financialYear(), y.from(), y.to(), today.isAfter(y.to()), c != null,
                    c == null ? null : c.getClosedAt(), c == null ? null : names.get(c.getClosedBy()),
                    c != null && c.isChangedAfterClose(), open.drafts(), open.pendingDeductions(), open.awaitingStock());
        }).toList();
        List<LockStatusResult.Change> history = events.stream()
                .map(e -> new LockStatusResult.Change(e.getEventType(), e.getOldLockDate(), e.getNewLockDate(),
                        e.getFinancialYear(), e.getReason(), names.get(e.getUserId()), e.getAt()))
                .toList();
        return new LockStatusResult(role, today, firm.getGoLiveDate(), firm.getLockDate(), years, history);
    }

    /** One financial year: 1 April to 31 March. */
    private record Span(String financialYear, LocalDate from, LocalDate to) {
    }

    /** Every financial year from the go-live year to the current one, oldest first. */
    private static List<Span> years(LocalDate goLive, LocalDate today) {
        int first = startYear(goLive);
        int last = Math.max(first, startYear(today));
        List<Span> years = new ArrayList<>();
        for (int y = first; y <= last; y++) {
            LocalDate from = LocalDate.of(y, BusinessCalendar.FINANCIAL_YEAR_START, 1);
            years.add(new Span(BusinessCalendar.financialYearOf(from), from, LocalDate.of(y + 1, Month.MARCH, 31)));
        }
        return years;
    }

    private static int startYear(LocalDate date) {
        return Integer.parseInt(BusinessCalendar.financialYearOf(date).substring(0, 4));
    }

    // ---- helpers ---------------------------------------------------------------

    private Firm firm(Long firmId) {
        return firms.findFirm(firmId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
    }

    private LocalDate today() {
        return BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
    }

    private static LockEvent event(Long firmId, Long userId, LockEventType type, LocalDate old, LocalDate next,
                                   String financialYear, String reason) {
        LockEvent event = new LockEvent();
        event.setFirmId(firmId);
        event.setUserId(userId);
        event.setEventType(type);
        event.setOldLockDate(old);
        event.setNewLockDate(next);
        event.setFinancialYear(financialYear);
        event.setReason(reason);
        return event;
    }

    private static Map<String, Object> lockDate(LocalDate date) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("lockDate", date == null ? null : date.toString());
        return map;
    }

    private static String tidy(String text) {
        if (text == null) {
            return null;
        }
        String t = text.strip().replaceAll("\\s+", " ");
        return t.isEmpty() ? null : t;
    }
}
