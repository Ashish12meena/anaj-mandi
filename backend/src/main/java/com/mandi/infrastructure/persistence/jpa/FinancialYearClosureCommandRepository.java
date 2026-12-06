package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.period.FinancialYearClosure;

/** Writes to {@code financial_year_closures}. */
public interface FinancialYearClosureCommandRepository extends JpaRepository<FinancialYearClosure, Long> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update FinancialYearClosure c set c.changedAfterClose = true
            where c.firmId = :firmId and c.financialYear = :financialYear and c.changedAfterClose = false""")
    int markChangedAfterClose(@Param("firmId") Long firmId, @Param("financialYear") String financialYear);
}
