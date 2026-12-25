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

import com.mandi.application.port.in.CancelMoneyTransferUseCase;
import com.mandi.application.port.in.GetMoneyTransferUseCase;
import com.mandi.application.port.in.RecordMoneyTransferUseCase;
import com.mandi.application.port.in.dto.CancelMoneyTransferCommand;
import com.mandi.application.port.in.dto.MoneyTransferQuery;
import com.mandi.application.port.in.dto.MoneyTransferResult;
import com.mandi.application.port.in.dto.RecordMoneyTransferCommand;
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
 * Money moved between two of the firm's cash and bank accounts, e.g. cash drawn from the bank
 * (PRD 13.3): one account down, the other up by the same amount, the total unchanged. Each action needs its permission.
 *
 * <p><b>Recording</b>: the date is not after today and not locked; two different active accounts.
 * It gets the next PAY voucher and posts Dr the "to" account / Cr the "from" account. The "from"
 * account may go below zero: the screen warns first (PRD 13.4).
 *
 * <p><b>Cancelling</b> (owner, with a reason, while its date is open): the entry is reversed on its
 * own date and the record stays, marked cancelled.
 */
@Service
class MoneyTransferService implements RecordMoneyTransferUseCase, CancelMoneyTransferUseCase, GetMoneyTransferUseCase {

    static final String ENTITY = "money_transfer";
    private static final int MAX_REFERENCE = 100;
    private static final int MAX_NOTES = 2000;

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

    MoneyTransferService(LedgerRepositoryPort ledger, MoneyRepositoryPort money, MoneyMovementViews views,
                         FirmAccess access, PeriodGuard periods, DocumentNumberAllocator numbers, JournalPoster journal,
                         AuditRecorder audit, AppProperties properties, Clock clock) {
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
    public MoneyTransferResult record(RecordMoneyTransferCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.MONEY_TRANSFER);

        List<FieldViolation> problems = new ArrayList<>();
        LocalDate today = BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
        if (c.transferDate() == null) {
            problems.add(new FieldViolation("transferDate", FieldErrorCode.REQUIRED, "Enter the date."));
        } else if (c.transferDate().isAfter(today)) {
            problems.add(new FieldViolation("transferDate", FieldErrorCode.OUT_OF_RANGE, "The date cannot be later than today."));
        }
        if (c.fromAccountId() == null) {
            problems.add(new FieldViolation("fromAccountId", FieldErrorCode.REQUIRED, "Choose the account the money leaves."));
        }
        if (c.toAccountId() == null) {
            problems.add(new FieldViolation("toAccountId", FieldErrorCode.REQUIRED, "Choose the account the money goes to."));
        } else if (c.toAccountId().equals(c.fromAccountId())) {
            problems.add(new FieldViolation("toAccountId", FieldErrorCode.INVALID_FORMAT, "Choose two different accounts."));
        }
        BigDecimal amount = FarmerPaymentService.amount(problems, "amount", c.amount(), "Enter the amount moved.");
        if (c.mode() == null) {
            problems.add(new FieldViolation("mode", FieldErrorCode.REQUIRED, "Choose how the money moved."));
        }
        String reference = FarmerPaymentService.text(problems, "reference", c.reference(), MAX_REFERENCE, false);
        String notes = FarmerPaymentService.text(problems, "notes", c.notes(), MAX_NOTES, true);
        FarmerPaymentService.throwIfAny(problems);

        LocalDate date = c.transferDate();
        periods.requireOpen(firmId, date);
        MoneyAccount from = active(firmId, c.fromAccountId());
        MoneyAccount to = active(firmId, c.toAccountId());

        DocumentNumberAllocator.Allocated voucher = numbers.next(firmId, DocumentType.PAYMENT, date, actor);
        Payment p = new Payment();
        p.setFirmId(firmId);
        p.setVoucherNo(voucher.number());
        p.setFinancialYear(voucher.financialYear());
        p.setPaymentDate(date);
        p.setKind(PaymentKind.ACCOUNT_TRANSFER);
        p.setMoneyAccountId(from.getId());
        p.setToMoneyAccountId(to.getId());
        p.setAmount(amount);
        p.setMode(c.mode());
        p.setReference(reference);
        p.setNotes(notes);
        p.setCreatedBy(actor);
        p.setUpdatedBy(actor);
        p = money.savePayment(p);

        journal.post(firmId, date, JournalSourceType.PAYMENT, p.getId(),
                "Transfer " + p.getVoucherNo() + " from " + from.getName() + " to " + to.getName(), actor, List.of(
                        JournalPoster.Line.debit(to.getLedgerAccountId(), null, amount),
                        JournalPoster.Line.credit(from.getLedgerAccountId(), null, amount)));

        periods.recordedChange(firmId, date);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("voucherNo", p.getVoucherNo());
        after.put("date", date.toString());
        after.put("from", from.getName());
        after.put("to", to.getName());
        after.put("amount", amount.toPlainString());
        after.put("mode", c.mode().name().toLowerCase(Locale.ROOT));
        audit.record(firmId, actor, ENTITY, p.getId(), AuditAction.CREATE, null, after, null);
        return views.transfer(firmId, p);
    }

    @Override
    @Transactional
    public MoneyTransferResult cancel(CancelMoneyTransferCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.MONEY_CANCEL_TRANSFER);
        String reason = OwnerMoneyService.reason(c.reason());

        Payment p = money.lockPayment(firmId, PaymentKind.ACCOUNT_TRANSFER, c.transferId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.MONEY_TRANSFER_NOT_FOUND));
        if (!p.isActive()) {
            throw ApiException.of(MandiErrorCode.MONEY_TRANSFER_CANCELLED);
        }
        periods.requireOpen(firmId, p.getPaymentDate());
        journal.reverse(firmId, JournalSourceType.PAYMENT, p.getId(), "Cancelled: " + reason, actor);
        p.cancel(actor, clock.instant(), reason);
        p = money.savePayment(p);

        periods.recordedChange(firmId, p.getPaymentDate());
        audit.record(firmId, actor, ENTITY, p.getId(), AuditAction.CANCEL,
                Map.of("status", "active", "amount", p.getAmount().toPlainString()), Map.of("status", "cancelled"), reason);
        return views.transfer(firmId, p);
    }

    @Override
    @Transactional(readOnly = true)
    public MoneyTransferResult get(MoneyTransferQuery q) {
        access.require(q.firmId(), q.actorUserId(), Permission.MONEY_VIEW);
        Payment p = money.findPayment(q.firmId(), PaymentKind.ACCOUNT_TRANSFER, q.transferId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.MONEY_TRANSFER_NOT_FOUND));
        return views.transfer(q.firmId(), p);
    }

    private MoneyAccount active(long firmId, java.util.UUID id) {
        return ledger.findMoneyAccount(firmId, id).filter(MoneyAccount::isActive)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.MONEY_ACCOUNT_NOT_FOUND));
    }
}
