package com.mandi.application.service.sales;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.mandi.application.port.in.dto.PurchaseResult;
import com.mandi.application.port.in.dto.SavePurchaseCommand;
import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.service.stock.StockLedger;
import com.mandi.domain.calculation.PurchaseCalculation;
import com.mandi.domain.calculation.PurchaseInput;
import com.mandi.domain.calculation.PurchaseSettings;
import com.mandi.domain.calculation.SaleCalculation;
import com.mandi.domain.calculation.SaleCalculator;
import com.mandi.domain.calculation.SaleInput;
import com.mandi.domain.calculation.SaleSettings;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.entity.sales.SaleChargeLine;
import com.mandi.domain.entity.settings.ChargeRule;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.enums.ChargeAppliesTo;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.policy.RuleDates;

/**
 * The sale calculation as the use cases share it (Data Model 11.2): the sale charges in force for a
 * firm mandi, crop and date; the input from a sale, the user's charge choices and the godown + crop
 * holding; and writing the result back - result columns, charge lines and {@code calc_snapshot}.
 * Runs inside the caller's transaction.
 *
 * <p>Rules: active, in force on the sale date, for sales, and for the sale's crop or all crops
 * (crop-specific rules first). A sale without a mandi has no rules, only its one-off lines.
 *
 * <p>The snapshot keeps the typed inputs, the user's choices (so a draft opens again as it was
 * left), the holding it was costed against, every rule used with its values, and the result.
 */
@Service
class SaleCalculations {

    static final int SNAPSHOT_VERSION = 1;
    private static final Choices NO_CHOICES = new Choices(List.of(), List.of(), List.of());

    /** The user's charge choices, as stored in the snapshot. */
    record Choices(List<UUID> addedRuleIds, List<SavePurchaseCommand.OneOff> oneOffs,
                   List<SavePurchaseCommand.LineChoice> lines) {

        Choices {
            addedRuleIds = List.copyOf(Objects.requireNonNullElse(addedRuleIds, List.of()));
            oneOffs = List.copyOf(Objects.requireNonNullElse(oneOffs, List.of()));
            lines = List.copyOf(Objects.requireNonNullElse(lines, List.of()));
        }

        PurchaseResult.Choices toResult() {
            return new PurchaseResult.Choices(addedRuleIds, oneOffs, lines);
        }
    }

    /**
     * The rules in force and what their lines point at.
     *
     * @param chargeRules by public id (as a string, the calculation's charge id)
     */
    record Rules(SaleSettings settings, Map<String, ChargeRule> chargeRules,
                 Map<Long, ExpenseCategory> categoriesById, Map<UUID, ExpenseCategory> categoriesByPublicId) {
    }

    private final FirmSettingsRepositoryPort firmSettings;
    private final LedgerRepositoryPort ledger;
    private final StockLedger stock;
    private final JsonMapper json;

    SaleCalculations(FirmSettingsRepositoryPort firmSettings, LedgerRepositoryPort ledger, StockLedger stock,
                     JsonMapper json) {
        this.firmSettings = firmSettings;
        this.ledger = ledger;
        this.stock = stock;
        this.json = json;
    }

    // ---- rules -----------------------------------------------------------------

    /** @param firmMandi null = no sale charges */
    Rules rules(long firmId, FirmMandi firmMandi, Long cropId, LocalDate date) {
        List<ChargeRule> charges = firmMandi == null ? List.of() : firmSettings.findChargeRules(firmMandi.getId()).stream()
                .filter(r -> r.isActive() && r.getAppliesTo() == ChargeAppliesTo.SALE
                        && RuleDates.inForce(r.getEffectiveFrom(), r.getEffectiveTo(), date)
                        && (r.getCropId() == null || r.getCropId().equals(cropId)))
                .sorted(Comparator.comparing(ChargeRule::getCropId, Comparator.comparing(Objects::isNull))
                        .thenComparing(ChargeRule::getSortOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(ChargeRule::getId))
                .toList();

        List<ExpenseCategory> categories = ledger.findCategories(firmId);
        Map<Long, ExpenseCategory> categoriesById = categories.stream()
                .collect(Collectors.toMap(ExpenseCategory::getId, Function.identity()));
        Map<UUID, ExpenseCategory> categoriesByPublicId = categories.stream()
                .collect(Collectors.toMap(ExpenseCategory::getPublicId, Function.identity()));

        Map<String, ChargeRule> chargeRules = new LinkedHashMap<>();
        List<PurchaseSettings.Charge> calcCharges = new ArrayList<>();
        for (ChargeRule r : charges) {
            String id = r.getPublicId().toString();
            chargeRules.put(id, r);
            ExpenseCategory category = r.getExpenseCategoryId() == null ? null : categoriesById.get(r.getExpenseCategoryId());
            calcCharges.add(new PurchaseSettings.Charge(id, r.getNameEn(), r.getNameHi(), r.getBasis(), r.getRate(),
                    r.getTreatment(), r.isAutoApply(), category == null ? null : category.getPublicId().toString(), false));
        }
        return new Rules(new SaleSettings(calcCharges), chargeRules, categoriesById, categoriesByPublicId);
    }

    /** The godown + crop holding now (not locked); null until both are chosen. */
    SaleInput.Stock holding(long firmId, Long godownId, Long cropId) {
        if (godownId == null || cropId == null) {
            return null;
        }
        return stock(stock.holding(firmId, godownId, cropId));
    }

    static SaleInput.Stock stock(StockLedger.Holding h) {
        return new SaleInput.Stock(h.quantityKg(), h.avgCostPerKg(), h.totalValue());
    }

    // ---- calculating -----------------------------------------------------------

    /** The rules plus this sale's one-off lines, which come after them. */
    static SaleSettings withOneOffs(Rules rules, Choices choices) {
        List<PurchaseSettings.Charge> oneOffs = choices.oneOffs().stream()
                .map(o -> new PurchaseSettings.Charge(o.key(), o.nameEn(), o.nameHi(), ChargeBasis.FIXED, o.amount(),
                        o.treatment(), true, o.expenseCategoryId() == null ? null : o.expenseCategoryId().toString(), true))
                .toList();
        return rules.settings().withCharges(oneOffs);
    }

    static SaleCalculation calculate(SaleSettings settings, Sale s, Choices choices, SaleInput.Stock holding) {
        return SaleCalculator.calculate(settings, new SaleInput(s.getQuantityKg(), s.getRate(), s.getRateUnit(),
                s.getBagCount() == null ? null : BigDecimal.valueOf(s.getBagCount()), holding,
                choices.addedRuleIds().stream().map(UUID::toString).toList(),
                choices.lines().stream()
                        .map(l -> new PurchaseInput.LineChoice(l.ruleId(), l.removed(), l.overrideAmount(), l.overrideReason()))
                        .toList()));
    }

    // ---- storing ---------------------------------------------------------------

    /**
     * Writes the result on the sale: amounts, charge lines and snapshot. A draft keeps what could be
     * worked out (a net receivable below zero stays empty until the charges are fixed) and no
     * costing: its cost of goods changes with the stock and is worked out again on confirmation,
     * which sets the cost per kg, cost of goods and margin.
     */
    void store(Sale s, Rules rules, SaleSettings used, SaleCalculation calc, Choices choices, SaleInput.Stock holding,
               Long actor, boolean confirming) {
        boolean worked = calc.grossAmount() != null;
        s.setGrossAmount(worked ? scale(calc.grossAmount().value(), 2) : null);
        s.setInvoiceDeductionsTotal(worked ? scale(calc.invoiceDeductionsTotal(), 2) : null);
        s.setFirmChargesTotal(worked ? scale(calc.firmChargesTotal(), 2) : null);
        boolean receivableOk = calc.netReceivable() != null && calc.netReceivable().signum() >= 0;
        s.setNetReceivable(receivableOk ? scale(calc.netReceivable(), 2) : null);
        s.setCostPerKg(confirming ? scale(holding.avgCostPerKg(), 6) : null);
        s.setCostOfGoods(confirming ? scale(calc.costOfGoods(), 2) : null);
        s.setMargin(confirming ? scale(calc.margin(), 2) : null);

        s.clearChargeLines();
        if (worked) {
            int order = 0;
            for (PurchaseCalculation.Line l : calc.allLines()) {
                s.addChargeLine(chargeLine(s.getFirmId(), l, rules, order++, actor));
            }
        }
        s.setCalcSnapshot(snapshot(s, used, calc, choices, holding));
        s.setUpdatedBy(actor);
    }

    private static BigDecimal scale(BigDecimal value, int places) {
        return value.setScale(places, RoundingMode.HALF_UP);
    }

    private static SaleChargeLine chargeLine(long firmId, PurchaseCalculation.Line l, Rules rules, int order, Long actor) {
        PurchaseSettings.Charge c = l.charge();
        ChargeRule rule = c.oneOff() ? null : rules.chargeRules().get(c.id());
        ExpenseCategory category = c.expenseCategory() == null ? null
                : rules.categoriesByPublicId().get(UUID.fromString(c.expenseCategory()));
        SaleChargeLine line = new SaleChargeLine();
        line.setFirmId(firmId);
        line.setChargeRuleId(rule == null ? null : rule.getId());
        line.setSortOrder(order);
        line.setNameEn(c.nameEn());
        line.setNameHi(c.nameHi());
        line.setBasis(c.basis());
        line.setRate(scale(c.rate(), 4));
        line.setTreatment(c.treatment());
        line.setExpenseCategoryId(category == null ? null : category.getId());
        // A fixed amount has no base: one of it.
        line.setBaseValue(scale(l.base() == null ? BigDecimal.ONE : l.base(), 4));
        line.setCalculatedAmountUnrounded(scale(l.calculated().unrounded(), 6));
        line.setCalculatedAmount(scale(l.calculated().value(), 2));
        line.setRemoved(l.removed());
        line.setOverridden(l.overridden());
        line.setOverrideAmount(l.overridden() ? scale(l.finalAmount(), 2) : null);
        line.setOverrideReason(l.overridden() ? l.overrideReason() : null);
        line.setFinalAmount(scale(l.finalAmount(), 2));
        line.setCreatedBy(actor);
        line.setUpdatedBy(actor);
        return line;
    }

    private String snapshot(Sale s, SaleSettings used, SaleCalculation calc, Choices choices, SaleInput.Stock holding) {
        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("quantityKg", s.getQuantityKg());
        inputs.put("rate", s.getRate());
        inputs.put("rateUnit", s.getRateUnit());
        inputs.put("bagCount", s.getBagCount());

        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("version", SNAPSHOT_VERSION);
        snap.put("saleDate", s.getSaleDate());
        snap.put("inputs", inputs);
        snap.put("choices", choices);
        snap.put("stock", holding);
        snap.put("settings", used);
        snap.put("result", calc);
        return json.writeValueAsString(snap);
    }

    private JsonNode snapshotPart(Sale s, String part) {
        if (s.getCalcSnapshot() == null) {
            return null;
        }
        // Decimals as written (299.60 stays 299.60), never through a double.
        JsonNode node = json.reader().with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .readTree(s.getCalcSnapshot()).get(part);
        return node == null || node.isNull() ? null : node;
    }

    /** The user's charge choices saved with the sale; none when it has no snapshot. */
    Choices choices(Sale s) {
        JsonNode node = snapshotPart(s, "choices");
        return node == null ? NO_CHOICES : json.treeToValue(node, Choices.class);
    }

    /** The holding the sale was last worked out with; null when none was chosen. */
    SaleInput.Stock savedHolding(Sale s) {
        JsonNode node = snapshotPart(s, "stock");
        return node == null ? null : json.treeToValue(node, SaleInput.Stock.class);
    }
}
