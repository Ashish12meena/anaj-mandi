package com.mandi.domain.enums;

/**
 * The effective-dated rules of a firm mandi that can be stopped from a date (PRD 5.4-5.6). Not
 * stored: it names which table a request about "a rule" means (charge_rules,
 * weight_deduction_rules, rounding_rules). Bag weights are ended by setting none.
 */
public enum MandiRuleKind {
    CHARGE,
    WEIGHT_DEDUCTION,
    ROUNDING
}
