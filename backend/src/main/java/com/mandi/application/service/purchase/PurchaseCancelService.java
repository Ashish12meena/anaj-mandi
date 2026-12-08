package com.mandi.application.service.purchase;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CancelPurchaseUseCase;
import com.mandi.application.port.in.dto.CancelPurchaseCommand;
import com.mandi.application.port.in.dto.PurchaseResult;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.ledger.JournalPoster;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.application.service.stock.StockLedger;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.purchase.StockReceipt;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.RecordStatus;
import com.mandi.domain.enums.StockSourceType;

/**
 * Cancelling a confirmed purchase (PRD 20.3, Data Model 12.3): owner only, with a reason, while
 * neither its date nor any of its receipts' dates is locked. Everything it did is undone, dated as
 * the original: its stock goes back out (STOCK_NOT_ENOUGH when it is no longer in the godown), its
 * entries are reversed, its firm-paid expenses and their payment are cancelled, and payments
 * applied to it become advances again. The purchase and its number stay, marked cancelled.
 */
@Service
class PurchaseCancelService implements CancelPurchaseUseCase {

    private final PurchaseRepositoryPort purchases;
    private final MoneyRepositoryPort money;
    private final FirmAccess access;
    private final PeriodGuard periods;
    private final JournalPoster journal;
    private final StockLedger stock;
    private final AuditRecorder audit;
    private final PurchaseViews views;
    private final Clock clock;

    PurchaseCancelService(PurchaseRepositoryPort purchases, MoneyRepositoryPort money, FirmAccess access,
                          PeriodGuard periods, JournalPoster journal, StockLedger stock, AuditRecorder audit,
                          PurchaseViews views, Clock clock) {
        this.purchases = purchases;
        this.money = money;
        this.access = access;
        this.periods = periods;
        this.journal = journal;
        this.stock = stock;
        this.audit = audit;
        this.views = views;
        this.clock = clock;
    }

    @Override
    @Transactional
    public PurchaseResult cancel(CancelPurchaseCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.requireOwner(firmId, actor);
        String reason = PurchaseFields.tidy(c.reason());
        if (reason == null) {
            throw PurchaseFields.invalid("reason", FieldErrorCode.REQUIRED, "Give a reason for cancelling.");
        }
        if (reason.length() > PurchaseFields.MAX_TEXT) {
            throw PurchaseFields.invalid("reason", FieldErrorCode.TOO_LONG, "The reason is too long.");
        }
        Purchase p = purchases.findForUpdate(firmId, c.purchaseId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PURCHASE_NOT_FOUND));
        if (!p.isConfirmed()) {
            throw ApiException.of(MandiErrorCode.PURCHASE_NOT_CONFIRMED);
        }
        periods.requireOpen(firmId, p.getPurchaseDate());
        List<StockReceipt> receipts = purchases.findReceipts(firmId, p.getId()).stream()
                .filter(r -> r.getStatus() == RecordStatus.ACTIVE).toList();
        receipts.forEach(r -> periods.requireOpen(firmId, r.getReceiptDate()));
        List<Expense> expenses = money.findExpensesOfPurchase(firmId, p.getId()).stream()
                .filter(e -> e.getStatus() == RecordStatus.ACTIVE).toList();
        expenses.forEach(e -> periods.requireOpen(firmId, e.getExpenseDate()));

        Instant now = clock.instant();
        String narration = "Cancelled: " + reason;
        for (StockReceipt r : receipts) {
            stock.reverse(firmId, StockSourceType.STOCK_RECEIPT, r.getId(), actor);
            journal.reverse(firmId, JournalSourceType.STOCK_RECEIPT, r.getId(), narration, actor);
            r.setStatus(RecordStatus.CANCELLED);
            r.setCancelledBy(actor);
            r.setCancelledAt(now);
            r.setCancelReason(reason);
            r.setUpdatedBy(actor);
            purchases.saveReceipt(r);
        }
        journal.reverse(firmId, JournalSourceType.PURCHASE, p.getId(), narration, actor);
        for (Expense e : expenses) {
            journal.reverse(firmId, JournalSourceType.EXPENSE, e.getId(), narration, actor);
            e.setStatus(RecordStatus.CANCELLED);
            e.setCancelledBy(actor);
            e.setCancelledAt(now);
            e.setCancelReason(reason);
            e.setUpdatedBy(actor);
            money.saveExpense(e);
        }
        List<Long> paymentIds = expenses.stream().map(Expense::getPaymentId).filter(Objects::nonNull).distinct().toList();
        if (!paymentIds.isEmpty()) {
            for (Payment pay : money.findPayments(firmId, paymentIds)) {
                if (pay.getStatus() == RecordStatus.ACTIVE) {
                    pay.setStatus(RecordStatus.CANCELLED);
                    pay.setCancelledBy(actor);
                    pay.setCancelledAt(now);
                    pay.setCancelReason(reason);
                    pay.setUpdatedBy(actor);
                    money.savePayment(pay);
                }
            }
        }
        purchases.releaseAllocations(firmId, p.getId(), actor, now);

        Map<String, Object> before = PurchaseDraftService.summary(p);
        p.cancel(actor, now, reason);
        p.setUpdatedBy(actor);
        p = purchases.save(p);
        periods.recordedChange(firmId, p.getPurchaseDate());
        audit.record(firmId, actor, PurchaseDraftService.ENTITY, p.getId(), AuditAction.CANCEL, before,
                Map.of("status", "cancelled"), reason);
        // Bulk updates above clear the persistence context: read the purchase again for the answer.
        Purchase done = purchases.find(firmId, c.purchaseId()).orElseThrow();
        return views.detail(done, MembershipRole.OWNER, actor);
    }
}
