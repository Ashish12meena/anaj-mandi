package com.mandi.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.application.port.out.FirmMandiView;
import com.mandi.domain.entity.settings.FirmMandi;

/** Reads from {@code firm_mandis} joined to {@code mandis}. */
public interface FirmMandiQueryRepository extends Repository<FirmMandi, Long> {

    @Query("""
            select new com.mandi.application.port.out.FirmMandiView(fm.id, m.publicId, m.nameEn, m.nameHi, fm.isDefault)
            from FirmMandi fm, Mandi m
            where m.id = fm.mandiId and fm.firmId = :firmId and fm.isActive = true
            order by fm.isDefault desc, m.nameEn, fm.id""")
    List<FirmMandiView> findActive(@Param("firmId") Long firmId);

    List<FirmMandi> findByFirmIdOrderByIdAsc(Long firmId);

    Optional<FirmMandi> findByFirmIdAndMandiIdAndIsActiveTrue(Long firmId, Long mandiId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select fm from FirmMandi fm where fm.firmId = :firmId and fm.mandiId = :mandiId and fm.isActive = true")
    Optional<FirmMandi> lockActive(@Param("firmId") Long firmId, @Param("mandiId") Long mandiId);
}
