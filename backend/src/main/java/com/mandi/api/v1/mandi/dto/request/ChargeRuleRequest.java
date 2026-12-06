package com.mandi.api.v1.mandi.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.mandi.domain.enums.ChargeAppliesTo;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;

/**
 * A charge (PRD 5.4): a new one, or the terms that replace a charge from {@code effectiveFrom}.
 *
 * @param appliesTo         required for a new charge; a change keeps the old rule's
 * @param cropId            null = all crops
 * @param rate              rupees per unit, a percentage (at most 100) or a fixed amount; up to 4 decimals
 * @param expenseCategoryId required when the treatment is FIRM_PAYS
 * @param autoApply         null = yes
 */
public record ChargeRuleRequest(
        ChargeAppliesTo appliesTo,
        UUID cropId,
        @NotBlank @Size(max = 100) String nameEn,
        @Size(max = 100) String nameHi,
        @Size(max = 500) String description,
        @NotNull ChargeBasis basis,
        @NotNull BigDecimal rate,
        @NotNull ChargeTreatment treatment,
        UUID expenseCategoryId,
        Boolean autoApply,
        @NotNull LocalDate effectiveFrom) {
}
