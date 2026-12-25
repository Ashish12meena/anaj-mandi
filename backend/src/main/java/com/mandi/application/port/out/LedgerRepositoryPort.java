package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;

/** Ledger accounts, cash/bank accounts and expense categories (db/migration/V1_05__ledger.sql). */
public interface LedgerRepositoryPort {

    LedgerAccount saveAccount(LedgerAccount account);

    ExpenseCategory saveCategory(ExpenseCategory category);

    MoneyAccount saveMoneyAccount(MoneyAccount account);

    /** The firm's expense categories, active or not, by English name. */
    List<ExpenseCategory> findCategories(long firmId);

    Optional<ExpenseCategory> findCategory(long firmId, UUID publicId);

    /** One of the firm's system accounts, by its key (e.g. "farmer_payable"). */
    Optional<LedgerAccount> findSystemAccount(long firmId, String systemKey);

    /** The firm's ledger accounts with these ids. */
    List<LedgerAccount> findAccounts(long firmId, Collection<Long> ids);

    /** The highest account code starting with {@code prefix}, e.g. "1102" for "11". */
    Optional<String> findMaxCode(long firmId, String prefix);

    /** Every cash and bank account of the firm, active or not. */
    List<MoneyAccount> findMoneyAccounts(long firmId);

    Optional<MoneyAccount> findMoneyAccount(long firmId, UUID publicId);

    /** True if the firm has a cash or bank account with this name, ignoring case. */
    boolean moneyAccountNameTaken(long firmId, String name);

    /** Debits minus credits posted to each of these ledger accounts (missing = nothing posted). */
    Map<Long, BigDecimal> balances(long firmId, Collection<Long> ledgerAccountIds);
}
