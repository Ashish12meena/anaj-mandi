package com.mandi.infrastructure.persistence.jpa;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;

/** Reads from {@code ledger_accounts} and {@code money_accounts}. */
public interface LedgerQueryRepository extends Repository<LedgerAccount, Long> {

    @Query("select a from LedgerAccount a where a.firmId = :firmId and a.systemKey = :systemKey")
    Optional<LedgerAccount> findSystem(@Param("firmId") Long firmId, @Param("systemKey") String systemKey);

    @Query("select a from LedgerAccount a where a.firmId = :firmId and a.id in :ids")
    List<LedgerAccount> findAll(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Query("select max(a.code) from LedgerAccount a where a.firmId = :firmId and a.code like :pattern")
    String findMaxCode(@Param("firmId") Long firmId, @Param("pattern") String pattern);

    @Query("select m from MoneyAccount m where m.firmId = :firmId order by lower(m.name), m.id")
    List<MoneyAccount> findMoneyAccounts(@Param("firmId") Long firmId);

    @Query("select m from MoneyAccount m where m.firmId = :firmId and m.publicId = :publicId")
    Optional<MoneyAccount> findMoneyAccount(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    @Query("select count(m) > 0 from MoneyAccount m where m.firmId = :firmId and lower(m.name) = lower(:name)")
    boolean moneyAccountNameTaken(@Param("firmId") Long firmId, @Param("name") String name);

    @Query("""
            select l.ledgerAccountId, sum(l.debit - l.credit) from JournalLine l
            where l.firmId = :firmId and l.ledgerAccountId in :ids
            group by l.ledgerAccountId""")
    List<Object[]> balances(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);
}
