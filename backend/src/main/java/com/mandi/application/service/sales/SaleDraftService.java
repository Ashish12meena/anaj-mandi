package com.mandi.application.service.sales;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CreateSaleDraftUseCase;
import com.mandi.application.port.in.DeleteSaleDraftUseCase;
import com.mandi.application.port.in.UpdateSaleDraftUseCase;
import com.mandi.application.port.in.dto.SaleRefCommand;
import com.mandi.application.port.in.dto.SaleResult;
import com.mandi.application.port.in.dto.SavePurchaseCommand;
import com.mandi.application.port.in.dto.SaveSaleCommand;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.CropView;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.SaleRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.firm.MandiSettingsAccess;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.application.service.purchase.ChargeChanges;
import com.mandi.application.service.purchase.PurchaseFields;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.calculation.SaleCalculation;
import com.mandi.domain.calculation.SaleSettings;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.PartyType;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.enums.RateUnit;

/**
 * Sale drafts (PRD 14.2, 20.2): save, change and delete. A draft has no number and changes no
 * balance or stock. Saving one needs SALE_DRAFT; someone else's draft is changed or deleted only
 * with SALE_EDIT_OTHERS_DRAFTS (DRAFT_NOT_YOURS). Every save works the preview out again with the charges in force on its
 * date and the godown's stock now, and keeps it, so the register shows the draft's figures.
 *
 * <p>A draft may be incomplete, but what it has must be well formed (VALIDATION_FAILED), point at
 * the firm's own client, crop, godown and mandi, and be dated after the lock date (DATE_LOCKED).
 */
@Service
class SaleDraftService implements CreateSaleDraftUseCase, UpdateSaleDraftUseCase, DeleteSaleDraftUseCase {

    static final String ENTITY = "sale";
    private static final int MAX_ONE_OFFS = 20;

    private final SaleRepositoryPort sales;
    private final PartyRepositoryPort parties;
    private final CropRepositoryPort crops;
    private final GodownRepositoryPort godowns;
    private final LedgerRepositoryPort ledger;
    private final FirmAccess access;
    private final MandiSettingsAccess mandiAccess;
    private final PeriodGuard periods;
    private final AuditRecorder audit;
    private final SaleCalculations calculations;
    private final SaleViews views;

    SaleDraftService(SaleRepositoryPort sales, PartyRepositoryPort parties, CropRepositoryPort crops,
                     GodownRepositoryPort godowns, LedgerRepositoryPort ledger, FirmAccess access,
                     MandiSettingsAccess mandiAccess, PeriodGuard periods, AuditRecorder audit,
                     SaleCalculations calculations, SaleViews views) {
        this.sales = sales;
        this.parties = parties;
        this.crops = crops;
        this.godowns = godowns;
        this.ledger = ledger;
        this.access = access;
        this.mandiAccess = mandiAccess;
        this.periods = periods;
        this.audit = audit;
        this.calculations = calculations;
        this.views = views;
    }

    @Override
    @Transactional
    public SaleResult create(SaveSaleCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmAccess.Member member = access.require(firmId, actor, Permission.SALE_DRAFT);
        Sale s = new Sale();
        s.setFirmId(firmId);
        s.setCreatedBy(actor);
        fill(s, c, member);
        s = sales.save(s);
        audit.record(firmId, actor, ENTITY, s.getId(), AuditAction.CREATE, null, summary(s), null);
        return views.detail(s, member, actor);
    }

    @Override
    @Transactional
    public SaleResult update(SaveSaleCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmAccess.Member member = access.requireAny(firmId, actor,
                Permission.SALE_DRAFT, Permission.SALE_EDIT_OTHERS_DRAFTS);
        Sale s = editableDraft(firmId, c.saleId(), member, actor);
        Map<String, Object> before = summary(s);
        fill(s, c, member);
        s = sales.save(s);
        audit.record(firmId, actor, ENTITY, s.getId(), AuditAction.UPDATE, before, summary(s), null);
        return views.detail(s, member, actor);
    }

    @Override
    @Transactional
    public void delete(SaleRefCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmAccess.Member member = access.requireAny(firmId, actor,
                Permission.SALE_DRAFT, Permission.SALE_EDIT_OTHERS_DRAFTS);
        Sale s = editableDraft(firmId, c.saleId(), member, actor);
        Map<String, Object> before = summary(s);
        long id = s.getId();
        sales.delete(s);
        audit.record(firmId, actor, ENTITY, id, AuditAction.DELETE, before, null, null);
    }

    /** The draft, locked; SALE_NOT_DRAFT once confirmed, DRAFT_NOT_YOURS for someone else's (staff). */
    private Sale editableDraft(Long firmId, UUID saleId, FirmAccess.Member member, Long actor) {
        Sale s = sales.findForUpdate(firmId, saleId).orElseThrow(() -> ApiException.of(MandiErrorCode.SALE_NOT_FOUND));
        if (!s.isDraft()) {
            throw ApiException.of(MandiErrorCode.SALE_NOT_DRAFT);
        }
        if (!SaleViews.editable(s, member, actor)) {
            throw ApiException.of(MandiErrorCode.DRAFT_NOT_YOURS);
        }
        return s;
    }

    // ---- filling a draft -------------------------------------------------------

    private void fill(Sale s, SaveSaleCommand c, FirmAccess.Member member) {
        long firmId = c.firmId();
        List<FieldViolation> problems = new ArrayList<>();
        if (c.saleDate() == null) {
            problems.add(new FieldViolation("saleDate", FieldErrorCode.REQUIRED, "Choose the date."));
        }
        RateUnit rateUnit = Objects.requireNonNullElse(c.rateUnit(), RateUnit.PER_QUINTAL);
        if (rateUnit == RateUnit.PER_BAG) {
            problems.add(new FieldViolation("rateUnit", FieldErrorCode.INVALID_VALUE, "Rate per bag is not supported yet."));
        }
        BigDecimal quantity = PurchaseFields.decimal(problems, "quantityKg", c.quantityKg(), 3, BigDecimal.ZERO, true,
                PurchaseFields.MAX_WEIGHT, "Enter a quantity above zero.");
        BigDecimal rate = PurchaseFields.decimal(problems, "rate", c.rate(), 4, BigDecimal.ZERO, false,
                PurchaseFields.MAX_RATE, "The rate cannot be less than zero.");
        Integer bagCount = PurchaseFields.whole(problems, "bagCount", c.bagCount(), 0, "Bags cannot be less than zero.");
        String vehicleNo = PurchaseFields.text(problems, "vehicleNo", c.vehicleNo(), false);
        String clientRef = PurchaseFields.text(problems, "clientRef", c.clientRef(), false);
        String notes = PurchaseFields.text(problems, "notes", c.notes(), true);
        SaleCalculations.Choices choices = choices(problems, c);
        PurchaseFields.throwIfAny(problems);
        if (!member.can(Permission.SALE_OVERRIDE_CHARGE)
                && ChargeChanges.any(calculations.choices(s).lines(), choices.lines(), choices.oneOffs())) {
            throw FirmAccess.refused(Permission.SALE_OVERRIDE_CHARGE);
        }

        periods.requireOpen(firmId, c.saleDate());
        FirmMandi firmMandi = c.mandiId() == null ? null : mandiAccess.firmMandi(firmId, c.mandiId());
        Party client = c.clientId() == null ? null : parties.find(firmId, PartyType.CLIENT, c.clientId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PARTY_NOT_FOUND));
        CropView crop = c.cropId() == null ? null : crops.findForFirm(firmId, c.cropId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
        Godown godown = c.godownId() == null ? null : godowns.find(firmId, c.godownId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.GODOWN_NOT_FOUND));
        for (SavePurchaseCommand.OneOff o : choices.oneOffs()) {
            if (o.expenseCategoryId() != null) {
                ledger.findCategory(firmId, o.expenseCategoryId()).filter(ExpenseCategory::isActive)
                        .orElseThrow(() -> ApiException.of(MandiErrorCode.EXPENSE_CATEGORY_NOT_FOUND));
            }
        }

        s.setSaleDate(c.saleDate());
        s.setFirmMandiId(firmMandi == null ? null : firmMandi.getId());
        s.setClientId(client == null ? null : client.getId());
        s.setCropId(crop == null ? null : crop.cropId());
        s.setGodownId(godown == null ? null : godown.getId());
        s.setQuantityKg(quantity);
        s.setRate(rate);
        s.setRateUnit(rateUnit);
        s.setBagCount(bagCount);
        s.setVehicleNo(vehicleNo);
        s.setClientRef(clientRef);
        s.setNotes(notes);

        SaleCalculations.Rules rules = calculations.rules(firmId, firmMandi, s.getCropId(), s.getSaleDate());
        SaleSettings used = SaleCalculations.withOneOffs(rules, choices);
        var holding = calculations.holding(firmId, s.getGodownId(), s.getCropId());
        SaleCalculation calc = SaleCalculations.calculate(used, s, choices, holding);
        calculations.store(s, rules, used, calc, choices, holding, c.actorUserId(), false);
    }

    /** The user's charge changes: optional rules added, one-off lines, removals and overrides (PRD 14.3). */
    private static SaleCalculations.Choices choices(List<FieldViolation> problems, SaveSaleCommand c) {
        List<SavePurchaseCommand.OneOff> oneOffs = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        List<SavePurchaseCommand.OneOff> given = Objects.requireNonNullElse(c.oneOffs(), List.of());
        if (given.size() > MAX_ONE_OFFS) {
            problems.add(new FieldViolation("oneOffs", FieldErrorCode.OUT_OF_RANGE, "Too many one-off lines."));
            given = List.of();
        }
        for (int i = 0; i < given.size(); i++) {
            SavePurchaseCommand.OneOff o = given.get(i);
            String field = "oneOffs[" + i + "]";
            String key = PurchaseFields.tidy(o.key());
            String name = PurchaseFields.tidy(o.nameEn());
            if (key == null || key.length() > 60 || !keys.add(key)) {
                problems.add(new FieldViolation(field + ".key", FieldErrorCode.INVALID_VALUE, "Each one-off line needs its own key."));
            }
            if (name == null) {
                problems.add(new FieldViolation(field + ".nameEn", FieldErrorCode.REQUIRED, "Enter the name."));
            } else if (name.length() > 100) {
                problems.add(new FieldViolation(field + ".nameEn", FieldErrorCode.TOO_LONG, "The name is too long."));
            }
            BigDecimal amount = o.amount() == null ? null : PurchaseFields.decimal(problems, field + ".amount", o.amount(), 2,
                    BigDecimal.ZERO, false, PurchaseFields.MAX_AMOUNT, "Enter an amount of zero or more.");
            if (o.amount() == null) {
                problems.add(new FieldViolation(field + ".amount", FieldErrorCode.REQUIRED, "Enter the amount."));
            }
            ChargeTreatment treatment = o.treatment();
            if (treatment != ChargeTreatment.DEDUCT_FROM_INVOICE && treatment != ChargeTreatment.FIRM_PAYS
                    && treatment != ChargeTreatment.OTHER_PARTY) {
                problems.add(new FieldViolation(field + ".treatment", FieldErrorCode.INVALID_VALUE,
                        "Choose who pays: deducted from the client bill, paid by the firm, or paid by another party."));
            }
            if (treatment == ChargeTreatment.FIRM_PAYS && o.expenseCategoryId() == null) {
                problems.add(new FieldViolation(field + ".expenseCategoryId", FieldErrorCode.REQUIRED,
                        "Choose the expense category."));
            }
            oneOffs.add(new SavePurchaseCommand.OneOff(key, name, PurchaseFields.tidy(o.nameHi()), amount, treatment,
                    treatment == ChargeTreatment.FIRM_PAYS ? o.expenseCategoryId() : null));
        }

        List<SavePurchaseCommand.LineChoice> lines = new ArrayList<>();
        List<SavePurchaseCommand.LineChoice> givenLines = Objects.requireNonNullElse(c.lines(), List.of());
        for (int i = 0; i < givenLines.size(); i++) {
            SavePurchaseCommand.LineChoice l = givenLines.get(i);
            String field = "lines[" + i + "]";
            if (PurchaseFields.tidy(l.ruleId()) == null) {
                problems.add(new FieldViolation(field + ".ruleId", FieldErrorCode.REQUIRED, "Say which line this is."));
                continue;
            }
            BigDecimal override = l.removed() ? null : PurchaseFields.decimal(problems, field + ".overrideAmount",
                    l.overrideAmount(), 2, BigDecimal.ZERO, false, PurchaseFields.MAX_AMOUNT, "Enter an amount of zero or more.");
            String reason = override == null ? null : PurchaseFields.tidy(l.overrideReason());
            if (override != null && reason == null) {
                problems.add(new FieldViolation(field + ".overrideReason", FieldErrorCode.REQUIRED,
                        "Give a reason for changing the amount."));
            }
            if (l.removed() || override != null) {
                lines.add(new SavePurchaseCommand.LineChoice(l.ruleId().strip(), l.removed(), override, reason));
            }
        }
        List<UUID> added = Objects.requireNonNullElse(c.addedRuleIds(), List.<UUID>of()).stream()
                .filter(Objects::nonNull).distinct().toList();
        return new SaleCalculations.Choices(added, oneOffs, lines);
    }

    // ---- audit -----------------------------------------------------------------

    /** What the audit log keeps of a sale: the inputs and the totals. */
    static Map<String, Object> summary(Sale s) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("saleDate", String.valueOf(s.getSaleDate()));
        map.put("status", s.getStatus().name());
        putIf(map, "saleNo", s.getSaleNo());
        putIf(map, "clientId", s.getClientId());
        putIf(map, "cropId", s.getCropId());
        putIf(map, "godownId", s.getGodownId());
        putIf(map, "firmMandiId", s.getFirmMandiId());
        putIf(map, "quantityKg", plain(s.getQuantityKg()));
        putIf(map, "rate", plain(s.getRate()));
        putIf(map, "rateUnit", s.getRateUnit() == null ? null : s.getRateUnit().name());
        putIf(map, "bagCount", s.getBagCount());
        putIf(map, "grossAmount", plain(s.getGrossAmount()));
        putIf(map, "invoiceDeductionsTotal", plain(s.getInvoiceDeductionsTotal()));
        putIf(map, "firmChargesTotal", plain(s.getFirmChargesTotal()));
        putIf(map, "netReceivable", plain(s.getNetReceivable()));
        putIf(map, "costOfGoods", plain(s.getCostOfGoods()));
        putIf(map, "margin", plain(s.getMargin()));
        return map;
    }

    private static String plain(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static void putIf(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }
}
