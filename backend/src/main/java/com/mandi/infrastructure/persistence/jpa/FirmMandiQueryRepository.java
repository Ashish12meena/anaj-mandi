package com.mandi.infrastructure.persistence.jpa;

import java.util.List;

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
}
