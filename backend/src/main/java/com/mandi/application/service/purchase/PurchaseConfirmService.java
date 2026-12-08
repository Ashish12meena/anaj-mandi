package com.mandi.application.service.purchase;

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

import com.mandi.application.port.in.ConfirmPurchaseUseCase;
import com.mandi.application.port.in.dto.ConfirmPurchaseCommand;
import com.mandi.application.port.in.dto.PurchaseResult;
import com.mandi.application.port.in.dto.SavePurchaseCommand;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.DocumentNumberAllocator;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.ledger.JournalPoster;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.application.service.stock.StockLedger;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.calculation.PurchaseCalculation;
import com.mandi.domain.calculation.PurchaseSettings;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.money.PaymentAllocation;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.purchase.PurchaseChargeLine;
import com.mandi.domain.entity.purchase.StockReceipt;
import com.mandi.domain.entity.settings.FirmMandi;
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
import com.mandi.domain.enums.StockReceiptMode;
import com.mandi.domain.enums.StockSourceType;
import com.mandi.domain.enums.WeightInputMode;

/**
 * Confirming a purchase (PRD 9.8, Data Model 12.1), all or nothing in one transaction:
 *
 * <ol>
 *   <li>the draft is complete, its date open, its farmer, crop, mandi and godown active;</li>
 *   <li>the server works it out again with the rules in force on its date; the net payable must be
 *       the one the user saw (PURCHASE_TOTAL_CHANGED), and not below zero;</li>
 *   <li>the bill number, the final calculation with its snapshot and charge lines;</li>
 *   <li>the books: Dr Stock in transit (gross amount), Cr Farmer payable (net payable), Cr Farmer
 *       deductions recovered (the rest; a debit when rounding the net payable up made it negative);</li>
 *   <li>in on-confirm mode the stock: a receipt for the whole net weight into the godown, Dr Stock /
 *       Cr Stock in transit at the gross amount, stock in at that value;</li>
 *   <li>firm-paid lines: one expense each, Dr its category, Cr Expenses payable - or the cash or bank
 *       account when they were paid, with one expense payment voucher for them all;</li>
 *   <li>the farmer's advances: payments not yet applied in full go to this purchase, oldest first
 *       (PRD 12.3), up to its net payable. A payment dated in the locked period cannot be applied
 *       again, so it stays an advance;</li>
 *   <li>the audit log: the confirmation and each removed or overridden line.</li>
 * </ol>
 */
@Service
class PurchaseConfirmService implements ConfirmPurchaseUseCase {

    private final PurchaseRepositoryPort purchases;
    private final FirmRepositoryPort firms;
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
    private final PurchaseCalculations calculations;
    private final PurchaseViews views;
    private final Clock clock;

    PurchaseConfirmService(PurchaseRepositoryPort purchases, FirmRepositoryPort firms,
                           FirmSettingsRepositoryPort firmSettings, PartyRepositoryPort parties, CropRepositoryPort crops,
                           GodownRepositoryPort godowns, LedgerRepositoryPort ledger, MoneyRepositoryPort money,
                           FirmAccess access, PeriodGuard periods, DocumentNumberAllocator numbers, JournalPoster journal,
                           StockLedger stock, AuditRecorder audit, PurchaseCalculations calculations, PurchaseViews views,
                           Clock clock) {
        this.purchases = purchases;
        this.firms = firms;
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
    public PurchaseResult confirm(ConfirmPurchaseCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        MembershipRole role = access.roleOf(firmId, actor);
        Purchase p = purchases.findForUpdate(firmId, c.purchaseId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PURCHASE_NOT_FOUND));
        if (!p.isDraft()) {
            throw ApiException.of(MandiErrorCode.PURCHASE_NOT_DRAFT);
        }
        if (!PurchaseViews.editable(p, role, actor)) {
            throw ApiException.of(MandiErrorCode.DRAFT_NOT_YOURS);
        }
        if (c.expectedNetPayable() == null) {
            throw PurchaseFields.invalid("expectedNetPayable", FieldErrorCode.REQUIRED, "Send the net payable shown.");
        }
        LocalDate date = p.getPurchaseDate();
        periods.requireOpen(firmId, date);
        Firm firm = firms.findFirm(firmId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
        boolean onConfirm = firm.getStockReceiptMode() == StockReceiptMode.ON_CONFIRM;

        List<FieldViolation> problems = new ArrayList<>();
        if (p.getFarmerId() == null) {
            problems.add(new FieldViolation("farmerId", FieldErrorCode.REQUIRED, "Choose the farmer."));
        }
        if (p.getCropId() == null) {
            problems.add(new FieldViolation("cropId", FieldErrorCode.REQUIRED, "Choose the crop."));
        }
        if (onConfirm && p.getGodownId() == null) {
            problems.add(new FieldViolation("godownId", FieldErrorCode.REQUIRED, "Choose the godown the stock goes into."));
        }
        PurchaseFields.throwIfAny(problems);

        FirmMandi firmMandi = firmSettings.findFirmMandis(firmId).stream()
                .filter(fm -> fm.getId().equals(p.getFirmMandiId()) && fm.isActive()).findFirst()
                .orElseThrow(() -> ApiException.of(MandiErrorCode.MANDI_NOT_FOUND));
        Party farmer = parties.findAllById(firmId, List.of(p.getFarmerId())).stream().findFirst()
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PARTY_NOT_FOUND));
        if (!farmer.isActive()) {
            throw ApiException.of(MandiErrorCode.PARTY_INACTIVE);
        }
        Crop crop = crops.findAllById(List.of(p.getCropId())).stream().filter(Crop::isActive).findFirst()
                .orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
        if (onConfirm) {
            Godown godown = godowns.findAll(firmId).stream().filter(g -> g.getId().equals(p.getGodownId())).findFirst()
                    .orElseThrow(() -> ApiException.of(MandiErrorCode.GODOWN_NOT_FOUND));
            if (!godown.isActive()) {
                throw ApiException.of(MandiErrorCode.GODOWN_INACTIVE);
            }
        }

        // Work it out again: the rules in force now are the authority (design guideline 7.4).
        PurchaseCalculations.Choices choices = calculations.choices(p);
        PurchaseCalculations.Rules rules = calculations.rules(firmId, firmMandi, crop.getId(), date);
        for (SavePurchaseCommand.OneOff o : choices.oneOffs()) {
            if (o.expenseCategoryId() != null && !rules.categoriesByPublicId().containsKey(o.expenseCategoryId())) {
                throw ApiException.of(MandiErrorCode.EXPENSE_CATEGORY_NOT_FOUND);
            }
        }
        PurchaseSettings used = PurchaseCalculations.withOneOffs(rules, choices);
        PurchaseCalculation calc = PurchaseCalculations.calculate(used, p, choices);
        checkComplete(calc);
        if (calc.netPayable().value().signum() < 0) {
            throw ApiException.of(MandiErrorCode.PURCHASE_NET_PAYABLE_NEGATIVE);
        }
        if (calc.netPayable().value().compareTo(c.expectedNetPayable()) != 0) {
            throw ApiException.of(MandiErrorCode.PURCHASE_TOTAL_CHANGED);
        }
        MoneyAccount paidFrom = null;
        if (c.expenseMoneyAccountId() != null && calc.firmChargesTotal().signum() > 0) {
            paidFrom = ledger.findMoneyAccount(firmId, c.expenseMoneyAccountId()).filter(MoneyAccount::isActive)
                    .orElseThrow(() -> ApiException.of(MandiErrorCode.MONEY_ACCOUNT_NOT_FOUND));
        }

        // Number, final calculation, books.
        DocumentNumberAllocator.Allocated number = numbers.next(firmId, DocumentType.PURCHASE, date, actor);
        calculations.store(p, rules, used, calc, choices, actor, true);
        Instant now = clock.instant();
        p.confirm(number.number(), number.financialYear(), actor, now);
        Purchase saved = purchases.save(p);

        postPurchase(saved, actor);
        if (onConfirm) {
            receiveAll(saved, actor);
        }
        firmPaidExpenses(saved, rules, paidFrom, c.expensePaymentMode(), actor);
        applyAdvances(saved, actor);
        saved = purchases.save(saved);

        periods.recordedChange(firmId, date);
        audit.record(firmId, actor, PurchaseDraftService.ENTITY, saved.getId(), AuditAction.CONFIRM, null,
                PurchaseDraftService.summary(saved), null);
        for (PurchaseChargeLine l : saved.getChargeLines()) {
            if (l.isRemoved() || l.isOverridden()) {
                Map<String, Object> after = new LinkedHashMap<>();
                after.put("line", l.getNameEn());
                after.put("calculated", l.getCalculatedAmount().toPlainString());
                after.put("final", l.getFinalAmount().toPlainString());
                audit.record(firmId, actor, PurchaseDraftService.ENTITY, saved.getId(),
                        l.isRemoved() ? AuditAction.REMOVE_LINE : AuditAction.OVERRIDE, null, after, l.getOverrideReason());
            }
        }
        // A bulk update (closed-year mark) may have cleared the persistence context: read it again.
        Purchase done = purchases.find(firmId, c.purchaseId()).orElseThrow();
        return views.detail(done, role, actor);
    }

    /** Everything needed is typed and the figures make a purchase (VALIDATION_FAILED otherwise). */
    private static void checkComplete(PurchaseCalculation calc) {
        List<FieldViolation> problems = new ArrayList<>();
        for (String m : calc.missing()) {
            switch (m) {
                case "actualWeight" -> problems.add(new FieldViolation("actualWeightKg", FieldErrorCode.REQUIRED, "Enter the weight."));
                case "bagCount" -> problems.add(new FieldViolation("bagCount", FieldErrorCode.REQUIRED, "Enter the number of bags."));
                case "bagCountForRules" -> problems.add(new FieldViolation("bagCount", FieldErrorCode.REQUIRED,
                        "Enter the number of bags: a per-bag rule needs it."));
                case "bagWeight" -> problems.add(new FieldViolation("bagWeightKg", FieldErrorCode.REQUIRED, "Enter the bag weight."));
                case "rate" -> problems.add(new FieldViolation("rate", FieldErrorCode.REQUIRED, "Enter the rate."));
                default -> problems.add(new FieldViolation(m, FieldErrorCode.REQUIRED, "This is required."));
            }
        }
        PurchaseFields.throwIfAny(problems);
        if (!calc.complete()) {
            throw new IllegalStateException("Nothing missing, yet the calculation is not complete");
        }
        if (calc.netWeight().value().signum() <= 0) {
            problems.add(new FieldViolation("netWeightKg", FieldErrorCode.OUT_OF_RANGE,
                    "The weight after deductions must be above zero."));
        }
        if (calc.grossAmount().value().signum() <= 0) {
            problems.add(new FieldViolation("rate", FieldErrorCode.OUT_OF_RANGE, "Enter a rate above zero."));
        }
        PurchaseFields.throwIfAny(problems);
    }

    // ---- books -----------------------------------------------------------------

    /** Dr Stock in transit; Cr Farmer payable and Farmer deductions recovered (Data Model 8.2). */
    private void postPurchase(Purchase p, Long actor) {
        long firmId = p.getFirmId();
        BigDecimal gross = p.getGrossAmount();
        BigDecimal payable = p.getNetPayable();
        // Deductions as booked: gross - payable, so the entry balances when rounding moved the payable.
        BigDecimal recovered = gross.subtract(payable);
        List<JournalPoster.Line> lines = new ArrayList<>();
        lines.add(JournalPoster.Line.debit(system(firmId, "stock_in_transit").getId(), null, gross));
        if (payable.signum() > 0) {
            lines.add(JournalPoster.Line.credit(system(firmId, JournalPoster.FARMER_PAYABLE).getId(), p.getFarmerId(), payable));
        }
        long recoveredAccount = system(firmId, "farmer_deductions_recovered").getId();
        if (recovered.signum() > 0) {
            lines.add(JournalPoster.Line.credit(recoveredAccount, null, recovered));
        } else if (recovered.signum() < 0) {
            lines.add(JournalPoster.Line.debit(recoveredAccount, null, recovered.negate()));
        }
        journal.post(firmId, p.getPurchaseDate(), JournalSourceType.PURCHASE, p.getId(),
                "Purchase " + p.getPurchaseNo(), actor, lines);
    }

    /** On-confirm mode: the whole net weight goes into the purchase's godown on its date (PRD 11.2). */
    private void receiveAll(Purchase p, Long actor) {
        long firmId = p.getFirmId();
        Integer bags = p.getBagCount() == null ? null
                : p.getBagCount() + (p.getWeightInputMode() == WeightInputMode.BAGS && p.getExtraWeightKg() != null ? 1 : 0);
        StockReceipt receipt = new StockReceipt();
        receipt.setFirmId(firmId);
        receipt.setPurchaseId(p.getId());
        receipt.setGodownId(p.getGodownId());
        receipt.setReceiptDate(p.getPurchaseDate());
        receipt.setQuantityKg(p.getNetWeightKg());
        receipt.setBagCount(bags);
        receipt.setCreatedBy(actor);
        receipt.setUpdatedBy(actor);
        receipt = purchases.saveReceipt(receipt);

        BigDecimal value = p.getGrossAmount();
        journal.post(firmId, p.getPurchaseDate(), JournalSourceType.STOCK_RECEIPT, receipt.getId(),
                "Stock received, purchase " + p.getPurchaseNo(), actor, List.of(
                        JournalPoster.Line.debit(system(firmId, "stock").getId(), null, value),
                        JournalPoster.Line.credit(system(firmId, "stock_in_transit").getId(), null, value)));
        stock.stockIn(firmId, p.getGodownId(), p.getCropId(), p.getPurchaseDate(), MovementType.PURCHASE_RECEIPT,
                p.getNetWeightKg(), bags, p.getCostPerKg(), value, StockSourceType.STOCK_RECEIPT, receipt.getId(), actor);
        p.received(p.getNetWeightKg());
    }

    /**
     * One expense per firm-paid line above zero (PRD 9.5), each with its own voucher number. Paid
     * ones share one expense payment voucher and credit the account; unpaid ones Expenses payable.
     */
    private void firmPaidExpenses(Purchase p, PurchaseCalculations.Rules rules, MoneyAccount paidFrom, PaymentMode mode,
                                  Long actor) {
        List<PurchaseChargeLine> firmPaid = p.getChargeLines().stream()
                .filter(l -> l.getTreatment() == ChargeTreatment.FIRM_PAYS && l.getFinalAmount().signum() > 0)
                .toList();
        if (firmPaid.isEmpty()) {
            return;
        }
        long firmId = p.getFirmId();
        LocalDate date = p.getPurchaseDate();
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
            payment.setAmount(firmPaid.stream().map(PurchaseChargeLine::getFinalAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
            payment.setMode(mode != null ? mode : paidFrom.getType() == MoneyAccountType.CASH ? PaymentMode.CASH : PaymentMode.OTHER);
            payment.setNotes("Charges paid on purchase " + p.getPurchaseNo());
            payment.setCreatedBy(actor);
            payment.setUpdatedBy(actor);
            payment = money.savePayment(payment);
        }
        long creditAccount = paidFrom != null ? paidFrom.getLedgerAccountId() : system(firmId, "expenses_payable").getId();
        for (PurchaseChargeLine l : firmPaid) {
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
            e.setPurchaseId(p.getId());
            e.setGodownId(p.getGodownId());
            e.setPurchaseChargeLineId(l.getId());
            e.setDescription(l.getNameEn() + ", purchase " + p.getPurchaseNo());
            e.setCreatedBy(actor);
            e.setUpdatedBy(actor);
            e = money.saveExpense(e);
            journal.post(firmId, date, JournalSourceType.EXPENSE, e.getId(), e.getDescription(), actor, List.of(
                    JournalPoster.Line.debit(category.getLedgerAccountId(), null, l.getFinalAmount()),
                    JournalPoster.Line.credit(creditAccount, null, l.getFinalAmount())));
        }
    }

    /**
     * Data Model 7.8: the farmer's unapplied payments settle this purchase, oldest first. The
     * purchase row is already locked; the payments are locked next (sql/v1/11_money.sql order).
     */
    private void applyAdvances(Purchase p, Long actor) {
        long firmId = p.getFirmId();
        BigDecimal outstanding = p.getNetPayable();
        if (outstanding.signum() <= 0) {
            return;
        }
        List<Payment> payments = money.lockFarmerPayments(firmId, p.getFarmerId());
        if (payments.isEmpty()) {
            return;
        }
        Map<Long, BigDecimal> allocated = money.allocatedAmounts(firmId, payments.stream().map(Payment::getId).toList());
        BigDecimal applied = BigDecimal.ZERO;
        for (Payment pay : payments) {
            if (outstanding.signum() <= 0) {
                break;
            }
            BigDecimal free = pay.getAmount().subtract(allocated.getOrDefault(pay.getId(), BigDecimal.ZERO));
            if (free.signum() <= 0 || periods.isLocked(firmId, pay.getPaymentDate())) {
                continue;
            }
            BigDecimal amount = free.min(outstanding);
            PaymentAllocation a = new PaymentAllocation();
            a.setFirmId(firmId);
            a.setPaymentId(pay.getId());
            a.setPurchaseId(p.getId());
            a.setAmount(amount);
            a.setAllocationDate(pay.getPaymentDate());
            a.setCreatedBy(actor);
            a.setUpdatedBy(actor);
            money.saveAllocation(a);
            outstanding = outstanding.subtract(amount);
            applied = applied.add(amount);
        }
        if (applied.signum() > 0) {
            p.paid(applied);
        }
    }

    private LedgerAccount system(long firmId, String key) {
        return ledger.findSystemAccount(firmId, key)
                .orElseThrow(() -> new IllegalStateException("Firm " + firmId + " has no " + key + " account"));
    }
}
