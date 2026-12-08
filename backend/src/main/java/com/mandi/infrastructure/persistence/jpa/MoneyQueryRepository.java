package com.mandi.infrastructure.persistence.jpa;

import java.util.Collection;
import java.util.List;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.RecordStatus;

/** Reads from {@code expenses} and {@code payments}. */
public interface MoneyQueryRepository extends Repository<Expense, Long> {

    @Query("select e from Expense e where e.firmId = :firmId and e.purchaseId = :purchaseId order by e.id")
    List<Expense> findByPurchase(@Param("firmId") Long firmId, @Param("purchaseId") Long purchaseId);

    @Query("select p from Payment p where p.firmId = :firmId and p.id in :ids")
    List<Payment> findPayments(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p from Payment p
            where p.firmId = :firmId and p.partyId = :partyId and p.kind = :kind and p.status = :active
            order by p.paymentDate, p.id""")
    List<Payment> lockPartyPayments(@Param("firmId") Long firmId, @Param("partyId") Long partyId,
                                    @Param("kind") PaymentKind kind, @Param("active") RecordStatus active);

    @Query("""
            select a.paymentId, sum(a.amount) from PaymentAllocation a
            where a.firmId = :firmId and a.paymentId in :ids and a.status = :active
            group by a.paymentId""")
    List<Object[]> allocatedAmounts(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids,
                                    @Param("active") AllocationStatus active);
}
