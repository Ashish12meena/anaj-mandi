package com.mandi.application.service.purchase;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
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
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.domain.calculation.CalcRounding;
import com.mandi.domain.calculation.PurchaseCalculation;
import com.mandi.domain.calculation.PurchaseCalculator;
import com.mandi.domain.calculation.PurchaseInput;
import com.mandi.domain.calculation.PurchaseSettings;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.purchase.PurchaseChargeLine;
import com.mandi.domain.entity.settings.ChargeRule;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.entity.settings.MandiCropDefault;
import com.mandi.domain.entity.settings.RoundingRule;
import com.mandi.domain.entity.settings.WeightDeductionRule;
import com.mandi.domain.enums.BagWeightSource;
import com.mandi.domain.enums.ChargeAppliesTo;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.RoundingTarget;
import com.mandi.domain.enums.WeightInputMode;
import com.mandi.domain.policy.RuleDates;

/**
 * The purchase calculation as the use cases share it (Data Model 11.1): the rules in force for a
 * firm mandi, crop and date; the input from a purchase and the user's charge choices; and writing
 * the result back - result columns, charge lines and {@code calc_snapshot}. Runs inside the
 * caller's transaction.
 *
 * <p>Rules: active, in force on the purchase date, for purchases, and for the purchase's crop or
 * all crops (crop-specific rules first). Without a crop, only all-crop rules apply.
 *
 * <p>The snapshot keeps the typed inputs, the user's choices (so a draft opens again as it was
 * left), every rule used with its values, and every step of the result.
 */
@Service
class PurchaseCalculations {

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
    record Rules(PurchaseSettings settings, Map<String, ChargeRule> chargeRules,
                 Map<Long, ExpenseCategory> categoriesById, Map<UUID, ExpenseCategory> categoriesByPublicId) {
    }

    private final FirmSettingsRepositoryPort firmSettings;
    private final CropRepositoryPort crops;
    private final LedgerRepositoryPort ledger;
    private final JsonMapper json;

    PurchaseCalculations(FirmSettingsRepositoryPort firmSettings, CropRepositoryPort crops, LedgerRepositoryPort ledger,
                         JsonMapper json) {
        this.firmSettings = firmSettings;
        this.crops = crops;
        this.ledger = ledger;
        this.json = json;
    }

    // ---- rules -----------------------------------------------------------------

    Rules rules(long firmId, FirmMandi firmMandi, Long cropId, LocalDate date) {
        long fm = firmMandi.getId();
        Comparator<Long> cropFirst = Comparator.comparing(Objects::isNull);

        List<ChargeRule> charges = firmSettings.findChargeRules(fm).stream()
                .filter(r -> r.isActive() && r.getAppliesTo() == ChargeAppliesTo.PURCHASE
                        && RuleDates.inForce(r.getEffectiveFrom(), r.getEffectiveTo(), date) && forCrop(r.getCropId(), cropId))
                .sorted(Comparator.comparing(ChargeRule::getCropId, cropFirst)
                        .thenComparing(ChargeRule::getSortOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(ChargeRule::getId))
                .toList();
        List<WeightDeductionRule> weights = firmSettings.findWeightDeductionRules(fm).stream()
                .filter(r -> r.isActive() && RuleDates.inForce(r.getEffectiveFrom(), r.getEffectiveTo(), date)
                        && forCrop(r.getCropId(), cropId))
                .sorted(Comparator.comparing(WeightDeductionRule::getCropId, cropFirst).thenComparing(WeightDeductionRule::getId))
                .toList();
        Map<RoundingTarget, CalcRounding> rounding = new EnumMap<>(RoundingTarget.class);
        for (RoundingRule r : firmSettings.findRoundingRules(fm)) {
            if (r.isActive() && RuleDates.inForce(r.getEffectiveFrom(), r.getEffectiveTo(), date)) {
                rounding.put(r.getTarget(), new CalcRounding(r.getPrecision(), r.getMode()));
            }
        }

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

        PurchaseSettings settings = new PurchaseSettings(
                bagWeightDefault(firmId, fm, cropId, date),
                weights.stream().map(w -> new PurchaseSettings.WeightDeduction(w.getBasis(), w.getValue())).toList(),
                firmMandi.getAmountWeightBasis(), calcCharges, rounding,
                new PurchaseSettings.PartBag(firmMandi.getPartBagMode(), firmMandi.getPartBagMinKg()));
        return new Rules(settings, chargeRules, categoriesById, categoriesByPublicId);
    }

    private static boolean forCrop(Long ruleCrop, Long cropId) {
        return ruleCrop == null || ruleCrop.equals(cropId);
    }

    /** Mandi + crop default on the date, else the firm's crop default (PRD 5.7). */
    private PurchaseSettings.BagWeightDefault bagWeightDefault(long firmId, long firmMandiId, Long cropId, LocalDate date) {
        if (cropId == null) {
            return null;
        }
        for (MandiCropDefault d : firmSettings.findBagWeights(firmMandiId)) {
            if (d.isActive() && cropId.equals(d.getCropId()) && RuleDates.inForce(d.getEffectiveFrom(), d.getEffectiveTo(), date)) {
                return new PurchaseSettings.BagWeightDefault(d.getBagWeightKg(), BagWeightSource.MANDI_CROP);
            }
        }
        return crops.findBagWeight(firmId, cropId)
                .map(d -> new PurchaseSettings.BagWeightDefault(d.getBagWeightKg(), BagWeightSource.CROP))
                .orElse(null);
    }

    // ---- calculating -----------------------------------------------------------

    /** The rules plus this purchase's one-off lines, which come after them. */
    static PurchaseSettings withOneOffs(Rules rules, Choices choices) {
        List<PurchaseSettings.Charge> oneOffs = choices.oneOffs().stream()
                .map(o -> new PurchaseSettings.Charge(o.key(), o.nameEn(), o.nameHi(), ChargeBasis.FIXED, o.amount(),
                        o.treatment(), true, o.expenseCategoryId() == null ? null : o.expenseCategoryId().toString(), true))
                .toList();
        return rules.settings().withCharges(oneOffs);
    }

    /** What was typed on the purchase, with the user's choices. */
    static PurchaseInput input(Purchase p, Choices choices) {
        BigDecimal typedBagWeight = p.getBagWeightSource() == BagWeightSource.TRANSACTION
                || p.getBagWeightSource() == BagWeightSource.MANUAL ? p.getBagWeightKg() : null;
        return new PurchaseInput(p.getWeightInputMode(),
                p.getBagCount() == null ? null : BigDecimal.valueOf(p.getBagCount()),
                typedBagWeight, p.getExtraWeightKg(), p.getActualWeightKg(), p.getRate(), p.getRateUnit(),
                p.getVehicleCount() == null ? null : BigDecimal.valueOf(p.getVehicleCount()),
                choices.addedRuleIds().stream().map(UUID::toString).toList(),
                choices.lines().stream()
                        .map(l -> new PurchaseInput.LineChoice(l.ruleId(), l.removed(), l.overrideAmount(), l.overrideReason()))
                        .toList());
    }

    static PurchaseCalculation calculate(PurchaseSettings settings, Purchase p, Choices choices) {
        return PurchaseCalculator.calculate(settings, input(p, choices));
    }

    // ---- storing ---------------------------------------------------------------

    /**
     * Writes the result on the purchase: result columns, charge lines and snapshot. A draft keeps
     * what could be worked out; a value the database would refuse (net weight not above zero, net
     * payable below zero) stays empty until the inputs are fixed. On confirmation every value is
     * there (the use case has checked), the default bag weight is written down and the cost per kg
     * is set.
     */
    void store(Purchase p, Rules rules, PurchaseSettings used, PurchaseCalculation calc, Choices choices, Long actor,
               boolean confirming) {
        PurchaseCalculation.BagWeight bw = calc.bagWeight();
        boolean typed = p.getBagWeightSource() == BagWeightSource.TRANSACTION || p.getBagWeightSource() == BagWeightSource.MANUAL;
        if (typed && bw != null) {
            p.setBagWeightSource(bw.source());
        } else if (confirming && p.getWeightInputMode() == WeightInputMode.BAGS && bw != null) {
            p.setBagWeightKg(scale(bw.value(), 3));
            p.setBagWeightSource(bw.source());
        }
        // Bags worked out from an actual weight: a draft keeps them empty (they follow the weight),
        // a confirmed purchase writes down the full bags.
        Integer typedBags = p.getBagCount();
        if (confirming && typedBags == null && calc.bagCount() != null) {
            p.setBagCount(calc.bagCount().intValueExact());
        }

        PurchaseCalculation.Rounded gross = calc.grossWeight();
        p.setGrossWeightKgUnrounded(gross == null ? null : scale(gross.unrounded(), 6));
        p.setGrossWeightKg(gross == null ? null : scale(gross.value(), 3));
        p.setWeightDeductionKgUnrounded(calc.weightDeduction() == null ? null : scale(calc.weightDeduction().unrounded(), 6));
        p.setWeightDeductionKg(calc.weightDeduction() == null ? null : scale(calc.weightDeduction().value(), 3));
        boolean netOk = calc.netWeight() != null && calc.netWeight().value().signum() > 0;
        p.setNetWeightKgUnrounded(netOk ? scale(calc.netWeight().unrounded(), 6) : null);
        p.setNetWeightKg(netOk ? scale(calc.netWeight().value(), 3) : null);
        p.setAmountWeightKg(netOk ? scale(calc.amountWeight(), 3) : null);
        p.setGrossAmountUnrounded(calc.grossAmount() == null ? null : scale(calc.grossAmount().unrounded(), 6));
        p.setGrossAmount(calc.grossAmount() == null ? null : scale(calc.grossAmount().value(), 2));
        p.setFarmerDeductionsTotal(gross == null ? null : scale(calc.farmerDeductionsTotal(), 2));
        p.setFirmChargesTotal(gross == null ? null : scale(calc.firmChargesTotal(), 2));
        boolean payableOk = calc.netPayable() != null && calc.netPayable().value().signum() >= 0;
        p.setNetPayableUnrounded(payableOk ? scale(calc.netPayable().unrounded(), 6) : null);
        p.setNetPayable(payableOk ? scale(calc.netPayable().value(), 2) : null);
        p.setCostPerKg(confirming ? costPerKg(calc) : null);

        p.clearChargeLines();
        if (gross != null) {
            int order = 0;
            for (PurchaseCalculation.Line l : calc.allLines()) {
                p.addChargeLine(chargeLine(p.getFirmId(), l, rules, order++, actor));
            }
        }
        p.setCalcSnapshot(snapshot(p, typedBags, used, calc, choices));
        p.setUpdatedBy(actor);
    }

    /**
     * A value at its column's scale, as the database keeps it, so a purchase reads the same before
     * and after it is loaded again (the snapshot keeps the exact values).
     */
    private static BigDecimal scale(BigDecimal value, int places) {
        return value.setScale(places, RoundingMode.HALF_UP);
    }

    /** Gross amount / net weight: what a kg of this stock cost (Data Model 11.1). */
    static BigDecimal costPerKg(PurchaseCalculation calc) {
        return calc.grossAmount().value().divide(calc.netWeight().value(), 6, RoundingMode.HALF_UP);
    }

    private static PurchaseChargeLine chargeLine(long firmId, PurchaseCalculation.Line l, Rules rules, int order, Long actor) {
        PurchaseSettings.Charge c = l.charge();
        ChargeRule rule = c.oneOff() ? null : rules.chargeRules().get(c.id());
        ExpenseCategory category = c.expenseCategory() == null ? null
                : rules.categoriesByPublicId().get(UUID.fromString(c.expenseCategory()));
        PurchaseChargeLine line = new PurchaseChargeLine();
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

    private String snapshot(Purchase p, Integer typedBags, PurchaseSettings used, PurchaseCalculation calc, Choices choices) {
        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("weightMode", p.getWeightInputMode());
        inputs.put("bagCount", typedBags);
        inputs.put("bagWeightKg", p.getBagWeightSource() == BagWeightSource.TRANSACTION
                || p.getBagWeightSource() == BagWeightSource.MANUAL ? p.getBagWeightKg() : null);
        inputs.put("extraWeightKg", p.getExtraWeightKg());
        inputs.put("actualWeightKg", p.getActualWeightKg());
        inputs.put("rate", p.getRate());
        inputs.put("rateUnit", p.getRateUnit());
        inputs.put("vehicleCount", p.getVehicleCount());

        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("version", SNAPSHOT_VERSION);
        snap.put("purchaseDate", p.getPurchaseDate());
        snap.put("inputs", inputs);
        snap.put("choices", choices);
        snap.put("settings", used);
        snap.put("result", calc);
        return json.writeValueAsString(snap);
    }

    /** The part-filled bag of an actual weight: {@code extra_weight_kg} is for bags mode only. */
    record PartBag(BigDecimal extraWeightKg, boolean counted, BigDecimal chargeBagCount) {
        static final PartBag NONE = new PartBag(null, false, null);
    }

    /** The part-filled bag as the saved calculation worked it out. */
    PartBag partBag(Purchase p) {
        JsonNode result = p.getCalcSnapshot() == null ? null : snapshotNode(p).get("result");
        if (result == null || result.isNull()) {
            return PartBag.NONE;
        }
        JsonNode counted = result.get("partBagCounted");
        return new PartBag(decimal(result.get("extraWeight")), counted != null && counted.asBoolean(),
                decimal(result.get("chargeBagCount")));
    }

    private static BigDecimal decimal(JsonNode n) {
        return n == null || n.isNull() ? null : n.decimalValue();
    }

    /** Decimals as written (299.60 stays 299.60), never through a double. */
    private JsonNode snapshotNode(Purchase p) {
        return json.reader().with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).readTree(p.getCalcSnapshot());
    }

    /** The user's charge choices saved with the purchase; none when it has no snapshot. */
    Choices choices(Purchase p) {
        if (p.getCalcSnapshot() == null) {
            return NO_CHOICES;
        }
        JsonNode node = snapshotNode(p).get("choices");
        return node == null || node.isNull() ? NO_CHOICES : json.treeToValue(node, Choices.class);
    }
}
