package com.mandi.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.firm.Godown;

/** Reads from {@code godowns}. */
public interface GodownQueryRepository extends Repository<Godown, Long> {

    @Query("""
            select g from Godown g
            where g.firmId = :firmId and g.isActive = true
            order by g.isDefault desc, lower(g.name), g.id""")
    List<Godown> findActive(@Param("firmId") Long firmId);

    @Query("select g from Godown g where g.firmId = :firmId and g.publicId = :publicId")
    Optional<Godown> findByPublicId(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);
}
