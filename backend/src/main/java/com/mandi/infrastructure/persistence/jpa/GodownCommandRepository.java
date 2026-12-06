package com.mandi.infrastructure.persistence.jpa;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.firm.Godown;

/** Writes to {@code godowns}. */
public interface GodownCommandRepository extends JpaRepository<Godown, Long> {

    /** Step 1 of changing the default: the unique index allows one default per firm at any moment. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Godown g set g.isDefault = false, g.updatedBy = :actor, g.updatedAt = :at
            where g.firmId = :firmId and g.isDefault = true and g.id <> :godownId""")
    int clearOtherDefaults(@Param("firmId") Long firmId, @Param("godownId") Long godownId,
                           @Param("actor") Long actor, @Param("at") Instant at);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Godown g set g.isDefault = true, g.updatedBy = :actor, g.updatedAt = :at
            where g.firmId = :firmId and g.id = :godownId and g.isDefault = false""")
    int markDefault(@Param("firmId") Long firmId, @Param("godownId") Long godownId,
                    @Param("actor") Long actor, @Param("at") Instant at);
}
