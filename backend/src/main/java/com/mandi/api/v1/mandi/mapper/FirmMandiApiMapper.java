package com.mandi.api.v1.mandi.mapper;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.mandi.dto.request.ChargeRuleRequest;
import com.mandi.api.v1.mandi.dto.request.FirmMandiOptionsRequest;
import com.mandi.api.v1.mandi.dto.request.RoundingRuleRequest;
import com.mandi.api.v1.mandi.dto.request.WeightRuleRequest;
import com.mandi.api.v1.mandi.dto.response.FirmMandiListResponse;
import com.mandi.api.v1.mandi.dto.response.FirmMandiResponse;
import com.mandi.api.v1.mandi.dto.response.MandiRulesResponse;
import com.mandi.api.v1.mandi.dto.response.StandardUpdateResponse;
import com.mandi.api.v1.masters.mapper.MastersApiMapper;
import com.mandi.application.port.in.dto.BagWeightRuleResult;
import com.mandi.application.port.in.dto.ChargeRuleResult;
import com.mandi.application.port.in.dto.CropNameResult;
import com.mandi.application.port.in.dto.FirmMandiListResult;
import com.mandi.application.port.in.dto.FirmMandiResult;
import com.mandi.application.port.in.dto.MandiRulesResult;
import com.mandi.application.port.in.dto.RoundingRuleResult;
import com.mandi.application.port.in.dto.SaveChargeRuleCommand;
import com.mandi.application.port.in.dto.SaveRoundingRuleCommand;
import com.mandi.application.port.in.dto.SaveWeightRuleCommand;
import com.mandi.application.port.in.dto.StandardUpdateResult;
import com.mandi.application.port.in.dto.UpdateFirmMandiOptionsCommand;
import com.mandi.application.port.in.dto.WeightRuleResult;

@Component
public class FirmMandiApiMapper {

    private final MastersApiMapper masters;

    public FirmMandiApiMapper(MastersApiMapper masters) {
        this.masters = masters;
    }

    // ------------------------------------------------------------------ requests

    public UpdateFirmMandiOptionsCommand toOptions(FirmMandiOptionsRequest r, long actor, Long firmId, UUID mandiId) {
        return new UpdateFirmMandiOptionsCommand(actor, firmId, mandiId, r.amountWeightBasis(), r.partBagMode(), r.partBagMinKg());
    }

    public SaveChargeRuleCommand toCharge(ChargeRuleRequest r, long actor, Long firmId, UUID mandiId, UUID ruleId) {
        return new SaveChargeRuleCommand(actor, firmId, mandiId, ruleId, r.appliesTo(), r.cropId(), r.nameEn(), r.nameHi(),
                r.description(), r.basis(), r.rate(), r.treatment(), r.expenseCategoryId(), r.autoApply(), r.effectiveFrom());
    }

    public SaveWeightRuleCommand toWeight(WeightRuleRequest r, long actor, Long firmId, UUID mandiId, UUID ruleId) {
        return new SaveWeightRuleCommand(actor, firmId, mandiId, ruleId, r.cropId(), r.basis(), r.value(), r.effectiveFrom());
    }

    public SaveRoundingRuleCommand toRounding(RoundingRuleRequest r, long actor, Long firmId, UUID mandiId, UUID ruleId) {
        return new SaveRoundingRuleCommand(actor, firmId, mandiId, ruleId, r.target(), r.precision(), r.mode(), r.effectiveFrom());
    }

    // ------------------------------------------------------------------ responses

    public FirmMandiListResponse toResponse(FirmMandiListResult r) {
        return new FirmMandiListResponse(r.myRole(), r.mandis().stream().map(this::toResponse).toList(),
                r.available().stream().map(masters::toResponse).toList());
    }

    public FirmMandiResponse toResponse(FirmMandiResult m) {
        return new FirmMandiResponse(m.id(), m.nameEn(), m.nameHi(), m.city(), m.district(), m.state(), m.isDefault(),
                m.addedOn(), m.amountWeightBasis(), m.partBagMode(), plain(m.partBagMinKg()), m.standardUpdateAvailable(),
                m.standardPublishedAt(), m.mandiActive());
    }

    public MandiRulesResponse toResponse(MandiRulesResult r) {
        return new MandiRulesResponse(r.myRole(), r.mandiId(), r.today(), r.lockDate(),
                r.charges().stream().map(FirmMandiApiMapper::charge).toList(),
                r.weightRules().stream().map(FirmMandiApiMapper::weight).toList(),
                r.roundingRules().stream().map(FirmMandiApiMapper::rounding).toList(),
                r.bagWeights().stream().map(FirmMandiApiMapper::bagWeight).toList(),
                r.expenseCategories().stream().map(c -> new MandiRulesResponse.Category(c.id(), c.nameEn(), c.nameHi(),
                        c.systemKey(), c.isActive())).toList());
    }

    public StandardUpdateResponse toResponse(StandardUpdateResult r) {
        return new StandardUpdateResponse(r.mandiId(), r.version(), r.appliedVersion(), r.publishedAt(),
                r.charges().stream().map(c -> new StandardUpdateResponse.Change<>(charge(c.current()), charge(c.standard()))).toList(),
                r.weightRules().stream().map(c -> new StandardUpdateResponse.Change<>(weight(c.current()), weight(c.standard()))).toList(),
                r.roundingRules().stream().map(c -> new StandardUpdateResponse.Change<>(rounding(c.current()), rounding(c.standard()))).toList(),
                r.bagWeights().stream().map(c -> new StandardUpdateResponse.Change<>(bagWeight(c.current()), bagWeight(c.standard()))).toList());
    }

    private static MandiRulesResponse.Charge charge(ChargeRuleResult c) {
        return c == null ? null : new MandiRulesResponse.Charge(c.id(), c.appliesTo(), crop(c.crop()), c.nameEn(), c.nameHi(),
                c.description(), c.basis(), plain(c.rate()), c.treatment(), c.expenseCategoryId(), c.autoApply(), c.sortOrder(),
                c.effectiveFrom(), c.effectiveTo(), c.isActive(), c.fromStandard());
    }

    private static MandiRulesResponse.WeightRule weight(WeightRuleResult w) {
        return w == null ? null : new MandiRulesResponse.WeightRule(w.id(), crop(w.crop()), w.basis(), plain(w.value()),
                w.effectiveFrom(), w.effectiveTo(), w.isActive(), w.fromStandard());
    }

    private static MandiRulesResponse.Rounding rounding(RoundingRuleResult r) {
        return r == null ? null : new MandiRulesResponse.Rounding(r.id(), r.target(), plain(r.precision()), r.mode(),
                r.effectiveFrom(), r.effectiveTo(), r.isActive(), r.fromStandard());
    }

    private static MandiRulesResponse.BagWeight bagWeight(BagWeightRuleResult b) {
        return b == null ? null : new MandiRulesResponse.BagWeight(b.id(), crop(b.crop()), plain(b.bagWeightKg()),
                b.effectiveFrom(), b.effectiveTo(), b.isActive(), b.fromStandard());
    }

    private static MandiRulesResponse.CropName crop(CropNameResult c) {
        return c == null ? null : new MandiRulesResponse.CropName(c.id(), c.nameEn(), c.nameHi());
    }

    /** "1.2500" -> "1.25", "50.000" -> "50". */
    private static String plain(BigDecimal value) {
        if (value == null) {
            return null;
        }
        BigDecimal stripped = value.stripTrailingZeros();
        return (stripped.scale() < 0 ? stripped.setScale(0) : stripped).toPlainString();
    }
}
