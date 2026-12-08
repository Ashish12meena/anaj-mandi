package com.mandi.infrastructure.persistence.jpa;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.opening.OpeningBalanceEntry;
import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.OpeningEntryType;
import com.mandi.domain.enums.RecordStatus;

/** Reads from {@code opening_balance_entries}. */
public interface OpeningBalanceQueryRepository extends Repository<OpeningBalanceEntry, Long> {

    @Query("select e from OpeningBalanceEntry e where e.firmId = :firmId order by e.createdAt, e.id")
    List<OpeningBalanceEntry> findAll(@Param("firmId") Long firmId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from OpeningBalanceEntry e where e.firmId = :firmId and e.publicId = :publicId")
    Optional<OpeningBalanceEntry> findForUpdate(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    @Query("""
            select count(e) > 0 from OpeningBalanceEntry e
            where e.firmId = :firmId and e.entryType = :type and e.status = :status and e.moneyAccountId = :moneyAccountId""")
    boolean existsForMoneyAccount(@Param("firmId") Long firmId, @Param("type") OpeningEntryType type,
                                  @Param("status") RecordStatus status, @Param("moneyAccountId") Long moneyAccountId);

    @Query("""
            select count(e) > 0 from OpeningBalanceEntry e
            where e.firmId = :firmId and e.entryType = :type and e.status = :status
              and e.godownId = :godownId and e.cropId = :cropId""")
    boolean existsForStock(@Param("firmId") Long firmId, @Param("type") OpeningEntryType type,
                           @Param("status") RecordStatus status, @Param("godownId") Long godownId,
                           @Param("cropId") Long cropId);

    @Query("""
            select e from OpeningBalanceEntry e
            where e.firmId = :firmId and e.entryType = :type and e.status = :status and e.amount > 0
              and (:partyId is null or e.partyId = :partyId)
            order by e.asOfDate, e.id""")
    List<OpeningBalanceEntry> findPartyDues(@Param("firmId") Long firmId, @Param("partyId") Long partyId,
                                            @Param("type") OpeningEntryType type, @Param("status") RecordStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select e from OpeningBalanceEntry e
            where e.firmId = :firmId and e.entryType = :type and e.status = :status and e.amount > 0
              and e.partyId = :partyId
            order by e.id""")
    List<OpeningBalanceEntry> lockPartyDues(@Param("firmId") Long firmId, @Param("partyId") Long partyId,
                                            @Param("type") OpeningEntryType type, @Param("status") RecordStatus status);

    @Query("select e from OpeningBalanceEntry e where e.firmId = :firmId and e.id in :ids")
    List<OpeningBalanceEntry> findAllById(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from OpeningBalanceEntry e where e.firmId = :firmId and e.id in :ids order by e.id")
    List<OpeningBalanceEntry> lockAllById(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Query("""
            select a.openingBalanceEntryId, sum(a.amount) from PaymentAllocation a
            where a.firmId = :firmId and a.openingBalanceEntryId in :ids and a.status = :active
            group by a.openingBalanceEntryId""")
    List<Object[]> paidAmounts(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids,
                               @Param("active") AllocationStatus active);
}
