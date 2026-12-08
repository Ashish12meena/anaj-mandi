package com.mandi.infrastructure.persistence.jpa;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.firm.DocumentSequence;
import com.mandi.domain.enums.DocumentType;

/** Writes to {@code document_sequences}: only through DocumentNumberAllocator. */
public interface DocumentSequenceCommandRepository extends JpaRepository<DocumentSequence, Long> {

    /** Creates the series row at number 1 if it is missing; two callers at once both end up with the one row. */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            INSERT INTO document_sequences (firm_id, doc_type, financial_year, prefix)
            VALUES (:firmId, :docType, :financialYear, :prefix)
            ON CONFLICT DO NOTHING""", nativeQuery = true)
    int ensureRow(@Param("firmId") Long firmId, @Param("docType") String docType,
                  @Param("financialYear") String financialYear, @Param("prefix") String prefix);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from DocumentSequence s
            where s.firmId = :firmId and s.docType = :type and s.financialYear = :financialYear""")
    Optional<DocumentSequence> lock(@Param("firmId") Long firmId, @Param("type") DocumentType type,
                                    @Param("financialYear") String financialYear);
}
