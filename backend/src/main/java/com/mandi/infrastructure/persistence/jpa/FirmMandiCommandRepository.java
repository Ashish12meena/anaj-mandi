package com.mandi.infrastructure.persistence.jpa;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.settings.FirmMandi;

/** Writes to {@code firm_mandis}. */
public interface FirmMandiCommandRepository extends JpaRepository<FirmMandi, Long> {

    /** Step 1 of changing the default: the unique index allows one default per firm at any moment. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update FirmMandi fm set fm.isDefault = false, fm.updatedBy = :actor, fm.updatedAt = :at
            where fm.firmId = :firmId and fm.isDefault = true and fm.id <> :firmMandiId""")
    int clearOtherDefaults(@Param("firmId") Long firmId, @Param("firmMandiId") Long firmMandiId,
                           @Param("actor") Long actor, @Param("at") Instant at);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update FirmMandi fm set fm.isDefault = true, fm.updatedBy = :actor, fm.updatedAt = :at
            where fm.firmId = :firmId and fm.id = :firmMandiId and fm.isDefault = false""")
    int markDefault(@Param("firmId") Long firmId, @Param("firmMandiId") Long firmMandiId,
                    @Param("actor") Long actor, @Param("at") Instant at);
}
