package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.ChargeAppliesTo;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;

/**
 * A charge rule (PRD 5.4). id and dates are null on the standard side of a standard update.
 *
 * @param crop         null = all crops
 * @param effectiveTo  null = open-ended
 * @param isActive     false = replaced by a rule starting on the same date (never applied on its own)
 * @param fromStandard copied from the mandi's standard settings
 */
public record ChargeRuleResult(
        UUID id,
        ChargeAppliesTo appliesTo,
        CropNameResult crop,
        String nameEn,
        String nameHi,
        String description,
        ChargeBasis basis,
        BigDecimal rate,
        ChargeTreatment treatment,
        UUID expenseCategoryId,
        boolean autoApply,
        int sortOrder,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        boolean isActive,
        boolean fromStandard) {
}
