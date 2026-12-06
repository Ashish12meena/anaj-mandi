package com.mandi.application.port.out;

import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;

/** Ledger accounts, cash/bank accounts and expense categories (sql/v1/05_ledger.sql). */
public interface LedgerRepositoryPort {

    LedgerAccount saveAccount(LedgerAccount account);

    ExpenseCategory saveCategory(ExpenseCategory category);

    MoneyAccount saveMoneyAccount(MoneyAccount account);
}
