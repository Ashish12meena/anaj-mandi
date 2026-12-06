package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;

/**
 * Every rule of one firm mandi, past, current and future (PRD 5.4-5.8).
 *
 * @param today             the business date (India), to tell current rules from past and future ones
 * @param lockDate          books locked up to this date; new rules start after it
 * @param expenseCategories the firm's categories, for "paid by firm" charges
 */
public record MandiRulesResult(
        MembershipRole myRole,
        UUID mandiId,
        LocalDate today,
        LocalDate lockDate,
        List<ChargeRuleResult> charges,
        List<WeightRuleResult> weightRules,
        List<RoundingRuleResult> roundingRules,
        List<BagWeightRuleResult> bagWeights,
        List<ExpenseCategoryOptionResult> expenseCategories) {
}
