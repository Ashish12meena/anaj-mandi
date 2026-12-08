package com.mandi.infrastructure.persistence.jpa;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;

/** Reads from {@code expenses} and {@code payments}. */
public interface MoneyQueryRepository extends Repository<Expense, Long> {

    @Query("select e from Expense e where e.firmId = :firmId and e.purchaseId = :purchaseId order by e.id")
    List<Expense> findByPurchase(@Param("firmId") Long firmId, @Param("purchaseId") Long purchaseId);

    @Query("select p from Payment p where p.firmId = :firmId and p.id in :ids")
    List<Payment> findPayments(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);
}
