package com.mandi.api.v1.admin.mapper;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.admin.dto.request.StandardBagWeightRequest;
import com.mandi.api.v1.admin.dto.request.StandardChargeRequest;
import com.mandi.api.v1.admin.dto.request.StandardMandiSettingsRequest;
import com.mandi.api.v1.admin.dto.request.StandardRoundingRuleRequest;
import com.mandi.api.v1.admin.dto.request.StandardWeightRuleRequest;
import com.mandi.application.port.in.dto.SaveStandardBagWeightCommand;
import com.mandi.application.port.in.dto.SaveStandardChargeCommand;
import com.mandi.application.port.in.dto.SaveStandardRoundingRuleCommand;
import com.mandi.application.port.in.dto.SaveStandardWeightRuleCommand;
import com.mandi.application.port.in.dto.UpdateStandardMandiSettingsCommand;
import com.mandi.api.v1.admin.dto.request.MandiRequest;
import com.mandi.api.v1.admin.dto.request.SystemCropRequest;
import com.mandi.api.v1.admin.dto.response.AdminMandiDetailResponse;
import com.mandi.api.v1.admin.dto.response.AdminMandiResponse;
import com.mandi.api.v1.admin.dto.response.AdminResponse;
import com.mandi.api.v1.admin.dto.response.SystemCropResponse;
import com.mandi.api.v1.identity.dto.request.LogInRequest;
import com.mandi.application.port.in.dto.AdminMandiDetailResult;
import com.mandi.application.port.in.dto.AdminMandiResult;
import com.mandi.application.port.in.dto.AdminResult;
import com.mandi.application.port.in.dto.LogInCommand;
import com.mandi.application.port.in.dto.SaveMandiCommand;
import com.mandi.application.port.in.dto.SaveSystemCropCommand;
import com.mandi.application.port.in.dto.SystemCropResult;

@Component
public class AdminApiMapper {

    public LogInCommand toCommand(LogInRequest r) {
        return new LogInCommand(r.mobile(), r.password());
    }

    public AdminResponse toResponse(AdminResult a) {
        return new AdminResponse(a.name(), a.mobile());
    }

    // ------------------------------------------------------------------ system crops

    public SaveSystemCropCommand toCommand(SystemCropRequest r, long adminUserId, UUID cropId) {
        return new SaveSystemCropCommand(adminUserId, cropId, r.nameEn(), r.nameHi());
    }

    public SystemCropResponse toResponse(SystemCropResult c) {
        return new SystemCropResponse(c.id(), c.nameEn(), c.nameHi(), c.isActive());
    }

    // ------------------------------------------------------------------ mandis

    public SaveMandiCommand toCommand(MandiRequest r, long adminUserId, UUID mandiId) {
        return new SaveMandiCommand(adminUserId, mandiId, r.nameEn(), r.nameHi(), r.district(), r.state());
    }

    public AdminMandiResponse toResponse(AdminMandiResult m) {
        return new AdminMandiResponse(m.id(), m.nameEn(), m.nameHi(), m.district(), m.state(), m.isActive(), m.isAppDefault(),
                m.publishedVersion(), m.publishedAt(), m.hasUnpublishedChanges(), m.purchaseCharges(), m.saleCharges(),
                m.firmsUsing());
    }

    public SaveStandardChargeCommand toCommand(StandardChargeRequest r, long adminUserId, UUID mandiId, UUID ruleId) {
        return new SaveStandardChargeCommand(adminUserId, mandiId, ruleId, r.appliesTo(), r.cropId(), r.nameEn(), r.nameHi(),
                r.description(), r.basis(), r.rate(), r.treatment(), r.expenseCategoryKey(), r.autoApply(), r.sortOrder());
    }

    public SaveStandardWeightRuleCommand toCommand(StandardWeightRuleRequest r, long adminUserId, UUID mandiId, UUID ruleId) {
        return new SaveStandardWeightRuleCommand(adminUserId, mandiId, ruleId, r.cropId(), r.basis(), r.value());
    }

    public SaveStandardRoundingRuleCommand toCommand(StandardRoundingRuleRequest r, long adminUserId, UUID mandiId, UUID ruleId) {
        return new SaveStandardRoundingRuleCommand(adminUserId, mandiId, ruleId, r.target(), r.precision(), r.mode());
    }

    public SaveStandardBagWeightCommand toCommand(StandardBagWeightRequest r, long adminUserId, UUID mandiId, UUID ruleId) {
        return new SaveStandardBagWeightCommand(adminUserId, mandiId, ruleId, r.cropId(), r.bagWeightKg());
    }

    public UpdateStandardMandiSettingsCommand toCommand(StandardMandiSettingsRequest r, long adminUserId, UUID mandiId) {
        return new UpdateStandardMandiSettingsCommand(adminUserId, mandiId, r.amountWeightBasis(), r.partBagMode(), r.partBagMinKg());
    }

    public AdminMandiDetailResponse toResponse(AdminMandiDetailResult d) {
        return new AdminMandiDetailResponse(toResponse(d.mandi()), d.amountWeightBasis(), d.partBagMode(), plain(d.partBagMinKg()),
                d.charges().stream().map(c -> new AdminMandiDetailResponse.Charge(c.id(), c.appliesTo(), crop(c.crop()), c.nameEn(),
                        c.nameHi(), c.description(), c.basis(), plain(c.rate()), c.treatment(), c.expenseCategoryKey(),
                        c.autoApply(), c.sortOrder())).toList(),
                d.weightRules().stream().map(w -> new AdminMandiDetailResponse.WeightRule(w.id(), crop(w.crop()), w.basis(),
                        plain(w.value()))).toList(),
                d.roundingRules().stream().map(r -> new AdminMandiDetailResponse.Rounding(r.id(), r.target(),
                        plain(r.precision()), r.mode())).toList(),
                d.bagWeights().stream().map(b -> new AdminMandiDetailResponse.BagWeight(b.id(), crop(b.crop()),
                        plain(b.bagWeightKg()))).toList());
    }

    private static AdminMandiDetailResponse.CropName crop(AdminMandiDetailResult.CropRef c) {
        return c == null ? null : new AdminMandiDetailResponse.CropName(c.id(), c.nameEn(), c.nameHi());
    }

    /** "1.2500" → "1.25", "50.000" → "50". */
    private static String plain(BigDecimal value) {
        if (value == null) {
            return null;
        }
        BigDecimal stripped = value.stripTrailingZeros();
        return (stripped.scale() < 0 ? stripped.setScale(0) : stripped).toPlainString();
    }
}
