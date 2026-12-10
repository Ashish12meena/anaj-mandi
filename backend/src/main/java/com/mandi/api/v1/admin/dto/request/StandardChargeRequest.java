package com.mandi.api.v1.admin.dto.request;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.Size;

import com.mandi.domain.enums.ChargeAppliesTo;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.ExpenseCategoryKey;

/**
 * A standard charge (PRD 5.4). Required fields are checked by the use case.
 *
 * @param appliesTo          for a new charge; a change keeps the old one's
 * @param cropId             a system crop; null = all crops
 * @param expenseCategoryKey required when the treatment is FIRM_PAYS
 * @param autoApply          null = yes
 * @param sortOrder          null = after the others (a change keeps its place)
 */
public record StandardChargeRequest(
        ChargeAppliesTo appliesTo,
        UUID cropId,
        @Size(max = 100) String nameEn,
        @Size(max = 100) String nameHi,
        @Size(max = 500) String description,
        ChargeBasis basis,
        BigDecimal rate,
        ChargeTreatment treatment,
        ExpenseCategoryKey expenseCategoryKey,
        Boolean autoApply,
        Integer sortOrder) {
}
