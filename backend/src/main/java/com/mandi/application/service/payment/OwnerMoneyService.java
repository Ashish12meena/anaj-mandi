package com.mandi.application.service.payment;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CancelOwnerMoneyUseCase;
import com.mandi.application.port.in.GetOwnerMoneyUseCase;
import com.mandi.application.port.in.RecordOwnerMoneyUseCase;
import com.mandi.application.port.in.dto.CancelOwnerMoneyCommand;
import com.mandi.application.port.in.dto.OwnerMoneyQuery;
import com.mandi.application.port.in.dto.OwnerMoneyResult;
import com.mandi.application.port.in.dto.RecordOwnerMoneyCommand;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.DocumentNumberAllocator;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.ledger.JournalPoster;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.DocumentType;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * Money the owner adds to the firm or takes out of it (PRD 13.3, 17.1, 17.3), each in one transaction.
 * It is neither income nor an expense, so it never touches profit. Recording and cancelling each need their permission.
 *
 * <p><b>Recording</b>: the date is not after today and not locked, the cash or bank account is active.
 * Money added gets the next RCT voucher and posts Dr the account / Cr Owner capital; money withdrawn
 * gets the next PAY voucher and posts Dr Owner drawings / Cr the account. An account may go below
 * zero: the screen warns first (PRD 13.4).
 *
 * <p><b>Cancelling</b> (with a reason, while its date is open): the entry is reversed on its own date
 * and the record stays, marked cancelled.
 */
@Service
class OwnerMoneyService implements RecordOwnerMoneyUseCase, CancelOwnerMoneyUseCase, GetOwnerMoneyUseCase {

    static final String ENTITY = "owner_money";
    static final String OWNER_CAPITAL = "owner_capital";
    static final String OWNER_DRAWINGS = "owner_drawings";
    private static final int MAX_REFERENCE = 100;
    private static final int MAX_NOTES = 2000;
    private static final int MAX_REASON = 500;

    private final LedgerRepositoryPort ledger;
    private final MoneyRepositoryPort money;
    private final MoneyMovementViews views;
    private final FirmAccess access;
    private final PeriodGuard periods;
    private final DocumentNumberAllocator numbers;
    private final JournalPoster journal;
    private final AuditRecorder audit;
    private final AppProperties properties;
    private final Clock clock;

    OwnerMoneyService(LedgerRepositoryPort ledger, MoneyRepositoryPort money, MoneyMovementViews views, FirmAccess access,
                      PeriodGuard periods, DocumentNumberAllocator numbers, JournalPoster journal, AuditRecorder audit,
                      AppProperties properties, Clock clock) {
        this.ledger = ledger;
        this.money = money;
        this.views = views;
        this.access = access;
        this.periods = periods;
        this.numbers = numbers;
        this.journal = journal;
        this.audit = audit;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public OwnerMoneyResult record(RecordOwnerMoneyCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.MONEY_OWNER_MONEY);

        List<FieldViolation> problems = new ArrayList<>();
        LocalDate today = BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
        boolean in = c.kind() == PaymentKind.OWNER_CAPITAL_IN;
        if (c.kind() == null) {
            problems.add(new FieldViolation("kind", FieldErrorCode.REQUIRED, "Choose whether money is added or withdrawn."));
        } else if (!in && c.kind() != PaymentKind.OWNER_WITHDRAWAL) {
            problems.add(new FieldViolation("kind", FieldErrorCode.INVALID_FORMAT, "Choose whether money is added or withdrawn."));
        }
        if (c.entryDate() == null) {
            problems.add(new FieldViolation("entryDate", FieldErrorCode.REQUIRED, "Enter the date."));
        } else if (c.entryDate().isAfter(today)) {
            problems.add(new FieldViolation("entryDate", FieldErrorCode.OUT_OF_RANGE, "The date cannot be later than today."));
        }
        BigDecimal amount = FarmerPaymentService.amount(problems, "amount", c.amount(), "Enter the amount.");
        if (c.moneyAccountId() == null) {
            problems.add(new FieldViolation("moneyAccountId", FieldErrorCode.REQUIRED, "Choose the cash or bank account."));
        }
        if (c.mode() == null) {
            problems.add(new FieldViolation("mode", FieldErrorCode.REQUIRED, "Choose how the money moved."));
        }
        String reference = FarmerPaymentService.text(problems, "reference", c.reference(), MAX_REFERENCE, false);
        String notes = FarmerPaymentService.text(problems, "notes", c.notes(), MAX_NOTES, true);
        FarmerPaymentService.throwIfAny(problems);

        LocalDate date = c.entryDate();
        periods.requireOpen(firmId, date);
        MoneyAccount account = ledger.findMoneyAccount(firmId, c.moneyAccountId()).filter(MoneyAccount::isActive)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.MONEY_ACCOUNT_NOT_FOUND));

        DocumentNumberAllocator.Allocated voucher = numbers.next(firmId, in ? DocumentType.RECEIPT : DocumentType.PAYMENT,
                date, actor);
        Payment p = new Payment();
        p.setFirmId(firmId);
        p.setVoucherNo(voucher.number());
        p.setFinancialYear(voucher.financialYear());
        p.setPaymentDate(date);
        p.setKind(c.kind());
        p.setMoneyAccountId(account.getId());
        p.setAmount(amount);
        p.setMode(c.mode());
        p.setReference(reference);
        p.setNotes(notes);
        p.setCreatedBy(actor);
        p.setUpdatedBy(actor);
        p = money.savePayment(p);

        long equity = system(firmId, in ? OWNER_CAPITAL : OWNER_DRAWINGS).getId();
        journal.post(firmId, date, JournalSourceType.PAYMENT, p.getId(),
                (in ? "Owner added money " : "Owner withdrew money ") + p.getVoucherNo(), actor, in
                        ? List.of(JournalPoster.Line.debit(account.getLedgerAccountId(), null, amount),
                                  JournalPoster.Line.credit(equity, null, amount))
                        : List.of(JournalPoster.Line.debit(equity, null, amount),
                                  JournalPoster.Line.credit(account.getLedgerAccountId(), null, amount)));

        periods.recordedChange(firmId, date);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("voucherNo", p.getVoucherNo());
        after.put("kind", c.kind().name().toLowerCase(Locale.ROOT));
        after.put("date", date.toString());
        after.put("account", account.getName());
        after.put("amount", amount.toPlainString());
        after.put("mode", c.mode().name().toLowerCase(Locale.ROOT));
        audit.record(firmId, actor, ENTITY, p.getId(), AuditAction.CREATE, null, after, null);
        return views.owner(firmId, p);
    }

    @Override
    @Transactional
    public OwnerMoneyResult cancel(CancelOwnerMoneyCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.MONEY_CANCEL_OWNER_MONEY);
        String reason = reason(c.reason());

        Payment p = lock(firmId, c.entryId());
        if (!p.isActive()) {
            throw ApiException.of(MandiErrorCode.OWNER_MONEY_CANCELLED);
        }
        periods.requireOpen(firmId, p.getPaymentDate());
        journal.reverse(firmId, JournalSourceType.PAYMENT, p.getId(), "Cancelled: " + reason, actor);
        p.cancel(actor, clock.instant(), reason);
        p = money.savePayment(p);

        periods.recordedChange(firmId, p.getPaymentDate());
        audit.record(firmId, actor, ENTITY, p.getId(), AuditAction.CANCEL,
                Map.of("status", "active", "amount", p.getAmount().toPlainString()), Map.of("status", "cancelled"), reason);
        return views.owner(firmId, p);
    }

    @Override
    @Transactional(readOnly = true)
    public OwnerMoneyResult get(OwnerMoneyQuery q) {
        access.require(q.firmId(), q.actorUserId(), Permission.MONEY_VIEW);
        Payment p = money.findPayment(q.firmId(), PaymentKind.OWNER_CAPITAL_IN, q.entryId())
                .or(() -> money.findPayment(q.firmId(), PaymentKind.OWNER_WITHDRAWAL, q.entryId()))
                .orElseThrow(() -> ApiException.of(MandiErrorCode.OWNER_MONEY_NOT_FOUND));
        return views.owner(q.firmId(), p);
    }

    private Payment lock(long firmId, java.util.UUID id) {
        return money.lockPayment(firmId, PaymentKind.OWNER_CAPITAL_IN, id)
                .or(() -> money.lockPayment(firmId, PaymentKind.OWNER_WITHDRAWAL, id))
                .orElseThrow(() -> ApiException.of(MandiErrorCode.OWNER_MONEY_NOT_FOUND));
    }

    /** A cancellation reason: required, at most 500 characters. */
    static String reason(String sent) {
        List<FieldViolation> problems = new ArrayList<>();
        String reason = FarmerPaymentService.text(problems, "reason", sent, MAX_REASON, false);
        if (reason == null && problems.isEmpty()) {
            problems.add(new FieldViolation("reason", FieldErrorCode.REQUIRED, "Give a reason for cancelling."));
        }
        FarmerPaymentService.throwIfAny(problems);
        return reason;
    }

    private LedgerAccount system(long firmId, String key) {
        return ledger.findSystemAccount(firmId, key)
                .orElseThrow(() -> new IllegalStateException("Firm " + firmId + " has no " + key + " account"));
    }
}
