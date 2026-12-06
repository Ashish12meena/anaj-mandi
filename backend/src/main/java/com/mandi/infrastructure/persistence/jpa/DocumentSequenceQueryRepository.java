package com.mandi.infrastructure.persistence.jpa;

import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.firm.DocumentSequence;

/** Reads from {@code document_sequences}. */
public interface DocumentSequenceQueryRepository extends Repository<DocumentSequence, Long> {

    @Query("select s from DocumentSequence s where s.firmId = :firmId and s.financialYear = :financialYear")
    List<DocumentSequence> findForYear(@Param("firmId") Long firmId, @Param("financialYear") String financialYear);
}
