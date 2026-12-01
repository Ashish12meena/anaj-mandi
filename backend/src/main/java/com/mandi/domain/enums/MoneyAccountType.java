package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Cash or bank account.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (money_accounts.type).
 */
public enum MoneyAccountType {
    CASH,
    BANK;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = MoneyAccountType.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<MoneyAccountType> {
        public JpaConverter() {
            super(MoneyAccountType.class);
        }
    }
}
