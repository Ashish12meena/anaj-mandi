package com.mandi.application.service.sales;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.ConfirmSaleUseCase;
import com.mandi.application.port.in.dto.ConfirmSaleCommand;
import com.mandi.application.port.in.dto.SaleResult;
import com.mandi.application.port.in.dto.SavePurchaseCommand;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.SaleRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.DocumentNumberAllocator;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.ledger.JournalPoster;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.application.service.purchase.PurchaseFields;
import com.mandi.application.service.stock.StockLedger;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.calculation.SaleCalculation;
import com.mandi.domain.calculation.SaleInput;
import com.mandi.domain.calculation.SaleSettings;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.money.PaymentAllocation;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.entity.sales.SaleChargeLine;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.entity.stock.StockMovement;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.DocumentType;
import com.mandi.domain.enums.ExpensePaymentStatus;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MoneyAccountType;
import com.mandi.domain.enums.MovementType;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.StockSourceType;

/**
 * Confirming a sale (PRD 14.5, Data Model 12.2), all or nothing in one transaction:
 *
 * <ol>
 *   <li>the draft is complete, its date open, its client, crop, godown (and mandi) active;</li>
 *   <li>the godown + crop holding is locked and the quantity checked against it (STOCK_NOT_ENOUGH);</li>
 *   <li>the server works it out again with the charges in force on its date and the locked holding;
 *       the net receivable must be the one the user saw (SALE_TOTAL_CHANGED), and not below zero;</li>
 *   <li>the bill number, the final calculation with its snapshot, charge lines and costing;</li>
 *   <li>the stock goes out of the godown at the average cost (a sale dispatch);</li>
 *   <li>the books, one entry: Dr Client receivable (net receivable), Dr Sale invoice deductions (the
 *       lines deducted from the bill), Cr Sales (gross amount); Dr Cost of goods sold, Cr Stock;</li>
 *   <li>firm-paid lines: one expense each, Dr its category, Cr Expenses payable - or the cash or bank
 *       account when they were paid, with one expense payment voucher for them all. Lines paid by
 *       another party are recorded only;</li>
 *   <li>the client's advances: receipts not yet applied in full go to this sale, oldest first (PRD
 *       12.3), up to its net receivable. A receipt dated in the locked period stays an advance;</li>
 *   <li>the audit log: the confirmation and each removed or overridden line.</li>
 * </ol>
 *
 * <p>Confirming does not change firm money: that happens when a client receipt is recorded.
 */
@Service
class SaleConfirmService implements ConfirmSaleUseCase {

    private final SaleRepositoryPort sales;
    private final FirmSettingsRepositoryPort firmSettings;
    private final PartyRepositoryPort parties;
    private final CropRepositoryPort crops;
    private final GodownRepositoryPort godowns;
    private final LedgerRepositoryPort ledger;
    private final MoneyRepositoryPort money;
    private final FirmAccess access;
    private final PeriodGuard periods;
    private final DocumentNumberAllocator numbers;
    private final JournalPoster journal;
    private final StockLedger stock;
    private final AuditRecorder audit;
    private final SaleCalculations calculations;
    private final SaleViews views;
    private final Clock clock;

    SaleConfirmService(SaleRepositoryPort sales, FirmSettingsRepositoryPort firmSettings, PartyRepositoryPort parties,
                       CropRepositoryPort crops, GodownRepositoryPort godowns, LedgerRepositoryPort ledger,
                       MoneyRepositoryPort money, FirmAccess access, PeriodGuard periods, DocumentNumberAllocator numbers,
                       JournalPoster journal, StockLedger stock, AuditRecorder audit, SaleCalculations calculations,
                       SaleViews views, Clock clock) {
        this.sales = sales;
        this.firmSettings = firmSettings;
        this.parties = parties;
        this.crops = crops;
        this.godowns = godowns;
        this.ledger = ledger;
        this.money = money;
        this.access = access;
        this.periods = periods;
        this.numbers = numbers;
        this.journal = journal;
        this.stock = stock;
        this.audit = audit;
        this.calculations = calculations;
        this.views = views;
        this.clock = clock;
    }

    @Override
    @Transactional
    public SaleResult confirm(ConfirmSaleCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        MembershipRole role = access.roleOf(firmId, actor);
        Sale s = sales.findForUpdate(firmId, c.saleId()).orElseThrow(() -> ApiException.of(MandiErrorCode.SALE_NOT_FOUND));
        if (!s.isDraft()) {
            throw ApiException.of(MandiErrorCode.SALE_NOT_DRAFT);
        }
        if (!SaleViews.editable(s, role, actor)) {
            throw ApiException.of(MandiErrorCode.DRAFT_NOT_YOURS);
        }
        if (c.expectedNetReceivable() == null) {
            throw PurchaseFields.invalid("expectedNetReceivable", FieldErrorCode.REQUIRED, "Send the net receivable shown.");
        }
        LocalDate date = s.getSaleDate();
        periods.requireOpen(firmId, date);

        List<FieldViolation> problems = new ArrayList<>();
        if (s.getClientId() == null) {
            problems.add(new FieldViolation("clientId", FieldErrorCode.REQUIRED, "Choose the client."));
        }
        if (s.getCropId() == null) {
            problems.add(new FieldViolation("cropId", FieldErrorCode.REQUIRED, "Choose the crop."));
        }
        if (s.getGodownId() == null) {
            problems.add(new FieldViolation("godownId", FieldErrorCode.REQUIRED, "Choose the godown the stock goes out of."));
        }
        if (s.getQuantityKg() == null) {
            problems.add(new FieldViolation("quantityKg", FieldErrorCode.REQUIRED, "Enter the quantity."));
        }
        if (s.getRate() == null || s.getRate().signum() <= 0) {
            problems.add(new FieldViolation("rate", FieldErrorCode.REQUIRED, "Enter a rate above zero."));
        }
        PurchaseFields.throwIfAny(problems);

        FirmMandi firmMandi = null;
        if (s.getFirmMandiId() != null) {
            firmMandi = firmSettings.findFirmMandis(firmId).stream()
                    .filter(fm -> fm.getId().equals(s.getFirmMandiId()) && fm.isActive()).findFirst()
                    .orElseThrow(() -> ApiException.of(MandiErrorCode.MANDI_NOT_FOUND));
        }
        Party client = parties.findAllById(firmId, List.of(s.getClientId())).stream().findFirst()
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PARTY_NOT_FOUND));
        if (!client.isActive()) {
            throw ApiException.of(MandiErrorCode.PARTY_INACTIVE);
        }
        Crop crop = crops.findAllById(List.of(s.getCropId())).stream().filter(Crop::isActive).findFirst()
                .orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
        Godown godown = godowns.findAll(firmId).stream().filter(g -> g.getId().equals(s.getGodownId())).findFirst()
                .orElseThrow(() -> ApiException.of(MandiErrorCode.GODOWN_NOT_FOUND));
        if (!godown.isActive()) {
            throw ApiException.of(MandiErrorCode.GODOWN_INACTIVE);
        }

        // The holding, locked: nothing else moves this godown + crop until the sale's stock is out.
        SaleInput.Stock holding = SaleCalculations.stock(stock.lockHolding(firmId, godown.getId(), crop.getId()));

        // Work it out again: the charges in force and the stock now are the authority.
        SaleCalculations.Choices choices = calculations.choices(s);
        SaleCalculations.Rules rules = calculations.rules(firmId, firmMandi, crop.getId(), date);
        for (SavePurchaseCommand.OneOff o : choices.oneOffs()) {
            if (o.expenseCategoryId() != null && !rules.categoriesByPublicId().containsKey(o.expenseCategoryId())) {
                throw ApiException.of(MandiErrorCode.EXPENSE_CATEGORY_NOT_FOUND);
            }
        }
        SaleSettings used = SaleCalculations.withOneOffs(rules, choices);
        SaleCalculation calc = SaleCalculations.calculate(used, s, choices, holding);
        if (!calc.complete()) {
            throw new IllegalStateException("Nothing missing, yet the sale calculation is not complete: " + calc.missing());
        }
        if (calc.grossAmount().value().signum() <= 0) {
            throw PurchaseFields.invalid("rate", FieldErrorCode.OUT_OF_RANGE, "The sale amount must be above zero.");
        }
        if (calc.insufficientStock()) {
            throw ApiException.of(MandiErrorCode.STOCK_NOT_ENOUGH);
        }
        if (calc.netReceivable().signum() < 0) {
            throw ApiException.of(MandiErrorCode.SALE_NET_RECEIVABLE_NEGATIVE);
        }
        if (calc.netReceivable().compareTo(c.expectedNetReceivable()) != 0) {
            throw ApiException.of(MandiErrorCode.SALE_TOTAL_CHANGED);
        }
        MoneyAccount paidFrom = null;
        if (c.expenseMoneyAccountId() != null && calc.firmChargesTotal().signum() > 0) {
            paidFrom = ledger.findMoneyAccount(firmId, c.expenseMoneyAccountId()).filter(MoneyAccount::isActive)
                    .orElseThrow(() -> ApiException.of(MandiErrorCode.MONEY_ACCOUNT_NOT_FOUND));
        }

        // Number, final calculation, stock, books.
        DocumentNumberAllocator.Allocated number = numbers.next(firmId, DocumentType.SALE, date, actor);
        calculations.store(s, rules, used, calc, choices, holding, actor, true);
        Instant now = clock.instant();
        s.confirm(number.number(), number.financialYear(), actor, now);
        Sale saved = sales.save(s);

        StockMovement out = stock.stockOut(firmId, saved.getGodownId(), saved.getCropId(), date, MovementType.SALE_DISPATCH,
                saved.getQuantityKg(), saved.getBagCount(), StockSourceType.SALE, saved.getId(), actor);
        if (out.getTotalCost().negate().compareTo(saved.getCostOfGoods()) != 0) {
            throw new IllegalStateException("Stock went out at " + out.getTotalCost().negate() + ", the sale costed "
                    + saved.getCostOfGoods());
        }
        postSale(saved, actor);
        firmPaidExpenses(saved, rules, paidFrom, c.expensePaymentMode(), actor);
        applyAdvances(saved, actor);
        saved = sales.save(saved);

        periods.recordedChange(firmId, date);
        audit.record(firmId, actor, SaleDraftService.ENTITY, saved.getId(), AuditAction.CONFIRM, null,
                SaleDraftService.summary(saved), null);
        for (SaleChargeLine l : saved.getChargeLines()) {
            if (l.isRemoved() || l.isOverridden()) {
                Map<String, Object> after = new LinkedHashMap<>();
                after.put("line", l.getNameEn());
                after.put("calculated", l.getCalculatedAmount().toPlainString());
                after.put("final", l.getFinalAmount().toPlainString());
                audit.record(firmId, actor, SaleDraftService.ENTITY, saved.getId(),
                        l.isRemoved() ? AuditAction.REMOVE_LINE : AuditAction.OVERRIDE, null, after, l.getOverrideReason());
            }
        }
        // A bulk update (closed-year mark) may have cleared the persistence context: read it again.
        Sale done = sales.find(firmId, c.saleId()).orElseThrow();
        return views.detail(done, role, actor);
    }

    // ---- books -----------------------------------------------------------------

    /**
     * One entry for the sale and its cost (Data Model 8.3), so a cancellation reverses both: Dr Client
     * receivable (net receivable) and Sale invoice deductions (the rest of the gross amount), Cr Sales
     * (gross amount); Dr Cost of goods sold, Cr Stock (cost of goods).
     */
    private void postSale(Sale s, Long actor) {
        long firmId = s.getFirmId();
        BigDecimal gross = s.getGrossAmount();
        BigDecimal receivable = s.getNetReceivable();
        BigDecimal deductions = gross.subtract(receivable);
        BigDecimal cost = s.getCostOfGoods();
        List<JournalPoster.Line> lines = new ArrayList<>();
        if (receivable.signum() > 0) {
            lines.add(JournalPoster.Line.debit(system(firmId, JournalPoster.CLIENT_RECEIVABLE).getId(), s.getClientId(), receivable));
        }
        if (deductions.signum() > 0) {
            lines.add(JournalPoster.Line.debit(system(firmId, "sale_invoice_deductions").getId(), null, deductions));
        }
        lines.add(JournalPoster.Line.credit(system(firmId, "sales").getId(), null, gross));
        if (cost.signum() > 0) {
            lines.add(JournalPoster.Line.debit(system(firmId, "cost_of_goods_sold").getId(), null, cost));
            lines.add(JournalPoster.Line.credit(system(firmId, "stock").getId(), null, cost));
        }
        journal.post(firmId, s.getSaleDate(), JournalSourceType.SALE, s.getId(), "Sale " + s.getSaleNo(), actor, lines);
    }

    /**
     * One expense per firm-paid line above zero (PRD 14.3), each with its own voucher number. Paid
     * ones share one expense payment voucher and credit the account; unpaid ones Expenses payable.
     */
    private void firmPaidExpenses(Sale s, SaleCalculations.Rules rules, MoneyAccount paidFrom, PaymentMode mode, Long actor) {
        List<SaleChargeLine> firmPaid = s.getChargeLines().stream()
                .filter(l -> l.getTreatment() == ChargeTreatment.FIRM_PAYS && l.getFinalAmount().signum() > 0)
                .toList();
        if (firmPaid.isEmpty()) {
            return;
        }
        long firmId = s.getFirmId();
        LocalDate date = s.getSaleDate();
        Payment payment = null;
        if (paidFrom != null) {
            DocumentNumberAllocator.Allocated voucher = numbers.next(firmId, DocumentType.PAYMENT, date, actor);
            payment = new Payment();
            payment.setFirmId(firmId);
            payment.setVoucherNo(voucher.number());
            payment.setFinancialYear(voucher.financialYear());
            payment.setPaymentDate(date);
            payment.setKind(PaymentKind.EXPENSE_PAYMENT);
            payment.setMoneyAccountId(paidFrom.getId());
            payment.setAmount(firmPaid.stream().map(SaleChargeLine::getFinalAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
            payment.setMode(mode != null ? mode : paidFrom.getType() == MoneyAccountType.CASH ? PaymentMode.CASH : PaymentMode.OTHER);
            payment.setNotes("Charges paid on sale " + s.getSaleNo());
            payment.setCreatedBy(actor);
            payment.setUpdatedBy(actor);
            payment = money.savePayment(payment);
        }
        long creditAccount = paidFrom != null ? paidFrom.getLedgerAccountId() : system(firmId, "expenses_payable").getId();
        for (SaleChargeLine l : firmPaid) {
            ExpenseCategory category = rules.categoriesById().get(l.getExpenseCategoryId());
            if (category == null) {
                throw ApiException.of(MandiErrorCode.EXPENSE_CATEGORY_NOT_FOUND);
            }
            DocumentNumberAllocator.Allocated voucher = numbers.next(firmId, DocumentType.EXPENSE, date, actor);
            Expense e = new Expense();
            e.setFirmId(firmId);
            e.setVoucherNo(voucher.number());
            e.setFinancialYear(voucher.financialYear());
            e.setExpenseDate(date);
            e.setExpenseCategoryId(category.getId());
            e.setAmount(l.getFinalAmount());
            e.setPaymentStatus(payment == null ? ExpensePaymentStatus.UNPAID : ExpensePaymentStatus.PAID);
            e.setPaymentId(payment == null ? null : payment.getId());
            e.setSaleId(s.getId());
            e.setGodownId(s.getGodownId());
            e.setSaleChargeLineId(l.getId());
            e.setDescription(l.getNameEn() + ", sale " + s.getSaleNo());
            e.setCreatedBy(actor);
            e.setUpdatedBy(actor);
            e = money.saveExpense(e);
            journal.post(firmId, date, JournalSourceType.EXPENSE, e.getId(), e.getDescription(), actor, List.of(
                    JournalPoster.Line.debit(category.getLedgerAccountId(), null, l.getFinalAmount()),
                    JournalPoster.Line.credit(creditAccount, null, l.getFinalAmount())));
        }
    }

    /**
     * Data Model 7.8: the client's unapplied receipts settle this sale, oldest first. The sale row is
     * already locked; the receipts are locked next (sql/v1/11_money.sql order).
     */
    private void applyAdvances(Sale s, Long actor) {
        long firmId = s.getFirmId();
        BigDecimal outstanding = s.getNetReceivable();
        if (outstanding.signum() <= 0) {
            return;
        }
        List<Payment> receipts = money.lockClientReceipts(firmId, s.getClientId());
        if (receipts.isEmpty()) {
            return;
        }
        Map<Long, BigDecimal> allocated = money.allocatedAmounts(firmId, receipts.stream().map(Payment::getId).toList());
        BigDecimal applied = BigDecimal.ZERO;
        for (Payment r : receipts) {
            if (outstanding.signum() <= 0) {
                break;
            }
            BigDecimal free = r.getAmount().subtract(allocated.getOrDefault(r.getId(), BigDecimal.ZERO));
            if (free.signum() <= 0 || periods.isLocked(firmId, r.getPaymentDate())) {
                continue;
            }
            BigDecimal amount = free.min(outstanding);
            PaymentAllocation a = new PaymentAllocation();
            a.setFirmId(firmId);
            a.setPaymentId(r.getId());
            a.setSaleId(s.getId());
            a.setAmount(amount);
            a.setAllocationDate(r.getPaymentDate());
            a.setCreatedBy(actor);
            a.setUpdatedBy(actor);
            money.saveAllocation(a);
            outstanding = outstanding.subtract(amount);
            applied = applied.add(amount);
        }
        if (applied.signum() > 0) {
            s.paid(applied);
        }
    }

    private LedgerAccount system(long firmId, String key) {
        return ledger.findSystemAccount(firmId, key)
                .orElseThrow(() -> new IllegalStateException("Firm " + firmId + " has no " + key + " account"));
    }
}
