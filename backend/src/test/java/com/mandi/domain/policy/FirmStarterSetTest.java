package com.mandi.domain.policy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mandi.domain.enums.ExpenseCategoryKey;

/** The starter set matches sql/v1 README section 4. */
class FirmStarterSetTest {

    @Test
    void fifteenSystemAccountsTenCategoriesAndCash() {
        assertThat(FirmStarterSet.SYSTEM_ACCOUNTS).hasSize(15);
        assertThat(FirmStarterSet.EXPENSE_CATEGORIES).extracting(FirmStarterSet.Category::key)
                .containsExactly(ExpenseCategoryKey.values());
    }

    @Test
    void everyLedgerCodeIsUnique() {
        List<String> codes = new ArrayList<>();
        FirmStarterSet.SYSTEM_ACCOUNTS.forEach(a -> codes.add(a.code()));
        FirmStarterSet.EXPENSE_CATEGORIES.forEach(c -> codes.add(c.ledgerCode()));
        codes.add(FirmStarterSet.CASH_LEDGER_CODE);
        assertThat(codes).doesNotHaveDuplicates().hasSize(26);
    }

    @Test
    void systemKeysAreUnique() {
        assertThat(FirmStarterSet.SYSTEM_ACCOUNTS).extracting(FirmStarterSet.Account::systemKey)
                .doesNotHaveDuplicates().doesNotContainNull();
    }
}
