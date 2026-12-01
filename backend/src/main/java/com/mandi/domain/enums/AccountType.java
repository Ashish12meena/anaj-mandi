package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Type of a ledger account.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (ledger_accounts.account_type).
 */
public enum AccountType {
    ASSET,
    LIABILITY,
    EQUITY,
    INCOME,
    EXPENSE;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = AccountType.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<AccountType> {
        public JpaConverter() {
            super(AccountType.class);
        }
    }
}
