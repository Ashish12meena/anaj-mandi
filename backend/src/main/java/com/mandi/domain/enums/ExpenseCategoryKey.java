package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Fixed key of the 10 seeded expense categories (PRD 15.2); the frontend translates it.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (expense_categories.system_key, standard_charge_rules.expense_category_key).
 */
public enum ExpenseCategoryKey {
    LABOUR,
    TRANSPORT,
    LOADING,
    MANDI_FEE,
    WEIGHMENT,
    BAGS,
    RENT,
    SALARY,
    ELECTRICITY,
    MISC;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = ExpenseCategoryKey.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<ExpenseCategoryKey> {
        public JpaConverter() {
            super(ExpenseCategoryKey.class);
        }
    }
}
