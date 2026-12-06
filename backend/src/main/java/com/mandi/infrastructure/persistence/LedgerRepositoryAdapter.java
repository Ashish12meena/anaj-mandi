package com.mandi.infrastructure.persistence;

import java.util.Objects;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.infrastructure.persistence.jpa.ExpenseCategoryCommandRepository;
import com.mandi.infrastructure.persistence.jpa.LedgerAccountCommandRepository;
import com.mandi.infrastructure.persistence.jpa.MoneyAccountCommandRepository;

@Component
class LedgerRepositoryAdapter implements LedgerRepositoryPort {

    private final LedgerAccountCommandRepository accounts;
    private final ExpenseCategoryCommandRepository categories;
    private final MoneyAccountCommandRepository moneyAccounts;

    LedgerRepositoryAdapter(LedgerAccountCommandRepository accounts, ExpenseCategoryCommandRepository categories,
                            MoneyAccountCommandRepository moneyAccounts) {
        this.accounts = accounts;
        this.categories = categories;
        this.moneyAccounts = moneyAccounts;
    }

    @Override
    public LedgerAccount saveAccount(LedgerAccount account) {
        Objects.requireNonNull(account.getFirmId(), "firmId");
        return accounts.save(account);
    }

    @Override
    public ExpenseCategory saveCategory(ExpenseCategory category) {
        Objects.requireNonNull(category.getFirmId(), "firmId");
        return categories.save(category);
    }

    @Override
    public MoneyAccount saveMoneyAccount(MoneyAccount account) {
        Objects.requireNonNull(account.getFirmId(), "firmId");
        return moneyAccounts.save(account);
    }
}
