package com.mandi.infrastructure.persistence;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import com.mandi.infrastructure.persistence.jpa.LedgerQueryRepository;
import com.mandi.infrastructure.persistence.jpa.MoneyAccountCommandRepository;

@Component
class LedgerRepositoryAdapter implements LedgerRepositoryPort {

    private final LedgerAccountCommandRepository accounts;
    private final ExpenseCategoryCommandRepository categories;
    private final MoneyAccountCommandRepository moneyAccounts;
    private final ExpenseCategoryQueryRepository categoryQuery;
    private final LedgerQueryRepository ledgerQuery;

    LedgerRepositoryAdapter(LedgerAccountCommandRepository accounts, ExpenseCategoryCommandRepository categories,
                            MoneyAccountCommandRepository moneyAccounts, ExpenseCategoryQueryRepository categoryQuery,
                            LedgerQueryRepository ledgerQuery) {
        this.accounts = accounts;
        this.categories = categories;
        this.moneyAccounts = moneyAccounts;
        this.categoryQuery = categoryQuery;
        this.ledgerQuery = ledgerQuery;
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

    @Override
    public Optional<LedgerAccount> findSystemAccount(long firmId, String systemKey) {
        return ledgerQuery.findSystem(firmId, systemKey);
    }

    @Override
    public List<LedgerAccount> findAccounts(long firmId, Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : ledgerQuery.findAll(firmId, ids);
    }

    @Override
    public Optional<String> findMaxCode(long firmId, String prefix) {
        return Optional.ofNullable(ledgerQuery.findMaxCode(firmId, prefix + "%"));
    }

    @Override
    public List<MoneyAccount> findMoneyAccounts(long firmId) {
        return ledgerQuery.findMoneyAccounts(firmId);
    }

    @Override
    public Optional<MoneyAccount> findMoneyAccount(long firmId, UUID publicId) {
        return ledgerQuery.findMoneyAccount(firmId, publicId);
    }

    @Override
    public boolean moneyAccountNameTaken(long firmId, String name) {
        return ledgerQuery.moneyAccountNameTaken(firmId, name);
    }

    @Override
    public Map<Long, BigDecimal> balances(long firmId, Collection<Long> ledgerAccountIds) {
        Map<Long, BigDecimal> result = new HashMap<>();
        if (ledgerAccountIds.isEmpty()) {
            return result;
        }
        for (Object[] row : ledgerQuery.balances(firmId, ledgerAccountIds)) {
            result.put((Long) row[0], (BigDecimal) row[1]);
        }
        return result;
    }
}
