package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.ChargeAppliesTo;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;

/**
 * Add a charge (ruleId null) or change one: the current rule ends the day before
 * {@code effectiveFrom} and the new one starts on it (PRD 5.4).
 *
 * @param appliesTo         ignored on a change (a rule stays a purchase or a sale charge)
 * @param cropId            null = all crops
 * @param expenseCategoryId required when the treatment is FIRM_PAYS
 * @param autoApply         null = yes
 */
public record SaveChargeRuleCommand(
        Long actorUserId,
        Long firmId,
        UUID mandiId,
        UUID ruleId,
        ChargeAppliesTo appliesTo,
        UUID cropId,
        String nameEn,
        String nameHi,
        String description,
        ChargeBasis basis,
        BigDecimal rate,
        ChargeTreatment treatment,
        UUID expenseCategoryId,
        Boolean autoApply,
        LocalDate effectiveFrom) {
}
