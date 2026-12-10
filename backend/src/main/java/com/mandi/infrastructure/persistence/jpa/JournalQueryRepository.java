package com.mandi.infrastructure.persistence.jpa;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.application.port.out.AccountLedgerLine;
import com.mandi.application.port.out.PartyLedgerLine;
import com.mandi.domain.entity.ledger.JournalEntry;
import com.mandi.domain.enums.JournalSourceType;

/** Reads from {@code journal_entries}. */
public interface JournalQueryRepository extends Repository<JournalEntry, Long> {

    @Query("""
            select e from JournalEntry e left join fetch e.lines
            where e.firmId = :firmId and e.sourceType = :sourceType and e.sourceId = :sourceId
              and e.reversesEntryId is null""")
    Optional<JournalEntry> findPosting(@Param("firmId") Long firmId, @Param("sourceType") JournalSourceType sourceType,
                                       @Param("sourceId") Long sourceId);

    @Query("""
            select new com.mandi.application.port.out.PartyLedgerLine(e.id, e.entryDate, e.sourceType, e.sourceId,
                   case when e.reversesEntryId is null then false else true end, l.debit, l.credit)
            from JournalLine l join l.journalEntry e
            where l.firmId = :firmId and l.partyId = :partyId
            order by e.entryDate, e.id, l.id""")
    List<PartyLedgerLine> findPartyLines(@Param("firmId") Long firmId, @Param("partyId") Long partyId);

    @Query("""
            select new com.mandi.application.port.out.AccountLedgerLine(e.id, e.entryDate, e.sourceType, e.sourceId,
                   case when e.reversesEntryId is null then false else true end, l.debit, l.credit)
            from JournalLine l join l.journalEntry e
            where l.firmId = :firmId and l.ledgerAccountId = :accountId and e.entryDate between :from and :to
            order by e.entryDate, e.id, l.id""")
    List<AccountLedgerLine> findAccountLines(@Param("firmId") Long firmId, @Param("accountId") Long accountId,
                                             @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select sum(l.debit - l.credit) from JournalLine l join l.journalEntry e
            where l.firmId = :firmId and l.ledgerAccountId = :accountId and e.entryDate < :date""")
    BigDecimal accountBalanceBefore(@Param("firmId") Long firmId, @Param("accountId") Long accountId,
                                    @Param("date") LocalDate date);
}
