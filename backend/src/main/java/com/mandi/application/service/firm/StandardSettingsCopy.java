package com.mandi.application.service.firm;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MandiRepositoryPort;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.entity.masters.StandardChargeRule;
import com.mandi.domain.entity.masters.StandardCropDefault;
import com.mandi.domain.entity.masters.StandardRoundingRule;
import com.mandi.domain.entity.masters.StandardWeightDeductionRule;
import com.mandi.domain.entity.settings.ChargeRule;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.entity.settings.MandiCropDefault;
import com.mandi.domain.entity.settings.RoundingRule;
import com.mandi.domain.entity.settings.WeightDeductionRule;
import com.mandi.domain.enums.ExpenseCategoryKey;

/**
 * Copies a mandi's standard settings into a firm (Data Model 5.8): when a firm is created, when
 * it adds a mandi, and when it applies a standard update. Every copied rule remembers the
 * standard rule it came from ({@code source_standard_rule_id}), which is how a later update
 * finds the firm rule to replace. Runs inside the caller's transaction.
 */
@Service
public class StandardSettingsCopy {

    private final MandiRepositoryPort mandis;
    private final FirmSettingsRepositoryPort settings;
    private final LedgerRepositoryPort ledger;

    StandardSettingsCopy(MandiRepositoryPort mandis, FirmSettingsRepositoryPort settings, LedgerRepositoryPort ledger) {
        this.mandis = mandis;
        this.settings = settings;
        this.ledger = ledger;
    }

    /**
     * Adds the mandi to the firm with every active standard rule, effective from {@code from}.
     * applied_standard_version is the mandi's latest published version: the firm has it all.
     */
    public FirmMandi addMandi(Long firmId, Long actor, Mandi mandi, LocalDate from, boolean isDefault) {
        FirmMandi firmMandi = new FirmMandi();
        firmMandi.setFirmId(firmId);
        firmMandi.setMandiId(mandi.getId());
        firmMandi.setDefault(isDefault);
        firmMandi.setAmountWeightBasis(mandi.getAmountWeightBasis());
        firmMandi.setPartBagMode(mandi.getPartBagMode());
        firmMandi.setPartBagMinKg(mandi.getPartBagMinKg());
        firmMandi.setAppliedStandardVersion(mandi.getStandardSettingsVersion());
        firmMandi.setCreatedBy(actor);
        firmMandi = settings.saveFirmMandi(firmMandi);
        Long firmMandiId = firmMandi.getId();

        Map<ExpenseCategoryKey, Long> categories = categoryIds(firmId);
        settings.saveChargeRules(mandis.findActiveChargeRules(mandi.getId()).stream()
                .map(s -> charge(s, firmId, firmMandiId, from, actor, categories)).toList());
        settings.saveWeightDeductionRules(mandis.findActiveWeightDeductionRules(mandi.getId()).stream()
                .map(s -> weightDeduction(s, firmId, firmMandiId, from, actor)).toList());
        settings.saveRoundingRules(mandis.findActiveRoundingRules(mandi.getId()).stream()
                .map(s -> rounding(s, firmId, firmMandiId, from, actor)).toList());
        settings.saveMandiCropDefaults(mandis.findActiveCropDefaults(mandi.getId()).stream()
                .map(s -> bagWeight(s, firmId, firmMandiId, from, actor)).toList());
        return firmMandi;
    }

    /** The firm's seeded categories by key: a "paid by firm" standard charge names a key, not a firm row. */
    public Map<ExpenseCategoryKey, Long> categoryIds(Long firmId) {
        Map<ExpenseCategoryKey, Long> ids = new EnumMap<>(ExpenseCategoryKey.class);
        List<ExpenseCategory> categories = ledger.findCategories(firmId);
        for (ExpenseCategory c : categories) {
            if (c.getSystemKey() != null) {
                ids.put(c.getSystemKey(), c.getId());
            }
        }
        return ids;
    }

    public ChargeRule charge(StandardChargeRule s, Long firmId, Long firmMandiId, LocalDate from, Long actor,
                             Map<ExpenseCategoryKey, Long> categories) {
        ChargeRule rule = new ChargeRule();
        rule.setFirmId(firmId);
        rule.setFirmMandiId(firmMandiId);
        rule.setCropId(s.getCropId());
        rule.setAppliesTo(s.getAppliesTo());
        rule.setNameEn(s.getNameEn());
        rule.setNameHi(s.getNameHi());
        rule.setDescription(s.getDescription());
        rule.setBasis(s.getBasis());
        rule.setRate(s.getRate());
        rule.setTreatment(s.getTreatment());
        if (s.getExpenseCategoryKey() != null) {
            Long category = categories.get(s.getExpenseCategoryKey());
            if (category == null) {
                throw new IllegalStateException("Firm " + firmId + " has no category " + s.getExpenseCategoryKey());
            }
            rule.setExpenseCategoryId(category);
        }
        rule.setAutoApply(s.isAutoApply());
        rule.setSortOrder(s.getSortOrder());
        rule.setEffectiveFrom(from);
        rule.setSourceStandardRuleId(s.getId());
        rule.setCreatedBy(actor);
        return rule;
    }

    public WeightDeductionRule weightDeduction(StandardWeightDeductionRule s, Long firmId, Long firmMandiId,
                                               LocalDate from, Long actor) {
        WeightDeductionRule rule = new WeightDeductionRule();
        rule.setFirmId(firmId);
        rule.setFirmMandiId(firmMandiId);
        rule.setCropId(s.getCropId());
        rule.setBasis(s.getBasis());
        rule.setValue(s.getValue());
        rule.setEffectiveFrom(from);
        rule.setSourceStandardRuleId(s.getId());
        rule.setCreatedBy(actor);
        return rule;
    }

    public RoundingRule rounding(StandardRoundingRule s, Long firmId, Long firmMandiId, LocalDate from, Long actor) {
        RoundingRule rule = new RoundingRule();
        rule.setFirmId(firmId);
        rule.setFirmMandiId(firmMandiId);
        rule.setTarget(s.getTarget());
        rule.setPrecision(s.getPrecision());
        rule.setMode(s.getMode());
        rule.setEffectiveFrom(from);
        rule.setSourceStandardRuleId(s.getId());
        rule.setCreatedBy(actor);
        return rule;
    }

    public MandiCropDefault bagWeight(StandardCropDefault s, Long firmId, Long firmMandiId, LocalDate from, Long actor) {
        MandiCropDefault bagWeight = new MandiCropDefault();
        bagWeight.setFirmId(firmId);
        bagWeight.setFirmMandiId(firmMandiId);
        bagWeight.setCropId(s.getCropId());
        bagWeight.setBagWeightKg(s.getBagWeightKg());
        bagWeight.setEffectiveFrom(from);
        bagWeight.setSourceStandardRuleId(s.getId());
        bagWeight.setCreatedBy(actor);
        return bagWeight;
    }
}
