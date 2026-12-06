package com.mandi.infrastructure.persistence;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.infrastructure.persistence.jpa.ExpenseCategoryCommandRepository;
import com.mandi.infrastructure.persistence.jpa.ExpenseCategoryQueryRepository;
import com.mandi.infrastructure.persistence.jpa.LedgerAccountCommandRepository;
import com.mandi.infrastructure.persistence.jpa.MoneyAccountCommandRepository;

@Component
class LedgerRepositoryAdapter implements LedgerRepositoryPort {

    private final LedgerAccountCommandRepository accounts;
    private final ExpenseCategoryCommandRepository categories;
    private final MoneyAccountCommandRepository moneyAccounts;
    private final ExpenseCategoryQueryRepository categoryQuery;

    LedgerRepositoryAdapter(LedgerAccountCommandRepository accounts, ExpenseCategoryCommandRepository categories,
                            MoneyAccountCommandRepository moneyAccounts, ExpenseCategoryQueryRepository categoryQuery) {
        this.accounts = accounts;
        this.categories = categories;
        this.moneyAccounts = moneyAccounts;
        this.categoryQuery = categoryQuery;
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

    @Override
    public List<ExpenseCategory> findCategories(long firmId) {
        return categoryQuery.findByFirmIdOrderByNameEnAscIdAsc(firmId);
    }

    @Override
    public Optional<ExpenseCategory> findCategory(long firmId, UUID publicId) {
        return categoryQuery.findByFirmIdAndPublicId(firmId, publicId);
    }
}
