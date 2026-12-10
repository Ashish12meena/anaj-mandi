package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.mandi.domain.enums.ChargeAppliesTo;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.ExpenseCategoryKey;

/**
 * A standard charge. {@code ruleId} null = a new charge; otherwise the charge to change, which keeps
 * its {@code appliesTo}.
 *
 * @param cropId             a system crop; null = all crops
 * @param expenseCategoryKey required when the firm pays the charge
 * @param autoApply          null = yes
 * @param sortOrder          null = after the others
 */
public record SaveStandardChargeCommand(long adminUserId, UUID mandiId, UUID ruleId, ChargeAppliesTo appliesTo, UUID cropId,
                                        String nameEn, String nameHi, String description, ChargeBasis basis, BigDecimal rate,
                                        ChargeTreatment treatment, ExpenseCategoryKey expenseCategoryKey, Boolean autoApply,
                                        Integer sortOrder) {
}
