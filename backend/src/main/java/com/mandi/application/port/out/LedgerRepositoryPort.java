package com.mandi.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;

/** Ledger accounts, cash/bank accounts and expense categories (sql/v1/05_ledger.sql). */
public interface LedgerRepositoryPort {

    LedgerAccount saveAccount(LedgerAccount account);

    ExpenseCategory saveCategory(ExpenseCategory category);

    MoneyAccount saveMoneyAccount(MoneyAccount account);

    /** The firm's expense categories, active or not, by English name. */
    List<ExpenseCategory> findCategories(long firmId);

    Optional<ExpenseCategory> findCategory(long firmId, UUID publicId);
}
