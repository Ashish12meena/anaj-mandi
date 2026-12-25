package com.mandi.application.service.sales;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CancelSaleUseCase;
import com.mandi.application.port.in.dto.CancelSaleCommand;
import com.mandi.application.port.in.dto.SaleResult;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.SaleRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.expense.ExpenseCanceller;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.ledger.JournalPoster;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.application.service.purchase.PurchaseFields;
import com.mandi.application.service.stock.StockLedger;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.enums.StockSourceType;

/**
 * Cancelling a confirmed sale (PRD 20.3): with a reason, while neither its date nor any
 * of its expenses' dates is locked. Everything it did is undone, dated as the original: its stock
 * comes back into the godown at the same cost, its entry (sale and cost of goods) is reversed, its
 * firm-paid expenses and their payment are cancelled, and receipts applied to it become client
 * advances again. Never blocked by stock: putting grain back cannot make a balance negative. The
 * sale and its number stay, marked cancelled.
 */
@Service
class SaleCancelService implements CancelSaleUseCase {

    private final SaleRepositoryPort sales;
    private final MoneyRepositoryPort money;
    private final FirmAccess access;
    private final PeriodGuard periods;
    private final JournalPoster journal;
    private final StockLedger stock;
    private final AuditRecorder audit;
    private final SaleViews views;
    private final ExpenseCanceller expenseCanceller;
    private final Clock clock;

    SaleCancelService(SaleRepositoryPort sales, MoneyRepositoryPort money, FirmAccess access, PeriodGuard periods,
                      JournalPoster journal, StockLedger stock, AuditRecorder audit, SaleViews views,
                      ExpenseCanceller expenseCanceller, Clock clock) {
        this.sales = sales;
        this.money = money;
        this.access = access;
        this.periods = periods;
        this.journal = journal;
        this.stock = stock;
        this.audit = audit;
        this.views = views;
        this.expenseCanceller = expenseCanceller;
        this.clock = clock;
    }

    @Override
    @Transactional
    public SaleResult cancel(CancelSaleCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmAccess.Member member = access.require(firmId, actor, Permission.SALE_CANCEL);
        String reason = PurchaseFields.tidy(c.reason());
        if (reason == null) {
            throw PurchaseFields.invalid("reason", FieldErrorCode.REQUIRED, "Give a reason for cancelling.");
        }
        if (reason.length() > PurchaseFields.MAX_TEXT) {
            throw PurchaseFields.invalid("reason", FieldErrorCode.TOO_LONG, "The reason is too long.");
        }
        Sale s = sales.findForUpdate(firmId, c.saleId()).orElseThrow(() -> ApiException.of(MandiErrorCode.SALE_NOT_FOUND));
        if (!s.isConfirmed()) {
            throw ApiException.of(MandiErrorCode.SALE_NOT_CONFIRMED);
        }
        periods.requireOpen(firmId, s.getSaleDate());
        List<Expense> expenses = money.lockExpensesOfSale(firmId, s.getId()).stream()
                .filter(Expense::isActive).toList();
        expenseCanceller.requireOpen(firmId, expenses);

        Instant now = clock.instant();
        String narration = "Cancelled: " + reason;
        stock.reverse(firmId, StockSourceType.SALE, s.getId(), actor);
        journal.reverse(firmId, JournalSourceType.SALE, s.getId(), narration, actor);
        expenseCanceller.cancel(firmId, expenses, reason, actor, now);
        sales.releaseAllocations(firmId, s.getId(), actor, now);

        Map<String, Object> before = SaleDraftService.summary(s);
        s.cancel(actor, now, reason);
        s.setUpdatedBy(actor);
        s = sales.save(s);
        periods.recordedChange(firmId, s.getSaleDate());
        audit.record(firmId, actor, SaleDraftService.ENTITY, s.getId(), AuditAction.CANCEL, before,
                Map.of("status", "cancelled"), reason);
        // Bulk updates above clear the persistence context: read the sale again for the answer.
        Sale done = sales.find(firmId, c.saleId()).orElseThrow();
        return views.detail(done, member, actor);
    }
}
