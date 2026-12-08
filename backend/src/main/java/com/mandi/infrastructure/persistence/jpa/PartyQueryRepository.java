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

import com.mandi.application.port.out.PartyBalanceView;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.enums.PartyType;

/** Reads from {@code parties}, and party balances from {@code journal_lines}. */
public interface PartyQueryRepository extends Repository<Party, Long> {

    @Query("""
            select p from Party p
            where p.firmId = :firmId and p.partyType = :type
            order by lower(p.name), p.id""")
    List<Party> findAll(@Param("firmId") Long firmId, @Param("type") PartyType type);

    @Query("select p from Party p where p.firmId = :firmId and p.partyType = :type and p.publicId = :publicId")
    Optional<Party> findByPublicId(@Param("firmId") Long firmId, @Param("type") PartyType type,
                                   @Param("publicId") UUID publicId);

    @Query("select p from Party p where p.firmId = :firmId and p.id in :ids")
    List<Party> findAllById(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Party p where p.firmId = :firmId and p.partyType = :type and p.publicId = :publicId")
    Optional<Party> findByPublicIdForUpdate(@Param("firmId") Long firmId, @Param("type") PartyType type,
                                            @Param("publicId") UUID publicId);

    @Query("""
            select p from Party p
            where p.firmId = :firmId and p.mobile = :mobile and (:exceptId is null or p.id <> :exceptId)
            order by lower(p.name), p.id""")
    List<Party> findByMobile(@Param("firmId") Long firmId, @Param("mobile") String mobile, @Param("exceptId") Long exceptId);

    @Query("""
            select new com.mandi.application.port.out.PartyBalanceView(l.partyId, sum(l.credit - l.debit), max(e.entryDate))
            from JournalLine l join l.journalEntry e
            where l.firmId = :firmId and l.partyId is not null
            group by l.partyId""")
    List<PartyBalanceView> findBalances(@Param("firmId") Long firmId);

    @Query("""
            select new com.mandi.application.port.out.PartyBalanceView(l.partyId, sum(l.credit - l.debit), max(e.entryDate))
            from JournalLine l join l.journalEntry e
            where l.firmId = :firmId and l.partyId = :partyId
            group by l.partyId""")
    Optional<PartyBalanceView> findBalance(@Param("firmId") Long firmId, @Param("partyId") Long partyId);
}
