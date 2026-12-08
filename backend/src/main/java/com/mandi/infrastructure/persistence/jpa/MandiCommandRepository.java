package com.mandi.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mandi.application.port.out.AdminMandiView;
import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.enums.ChargeAppliesTo;

/** Writes to {@code mandis} (platform administrator only) and the administrator's list of them. */
public interface MandiCommandRepository extends JpaRepository<Mandi, Long> {

    String VIEW = """
            select new com.mandi.application.port.out.AdminMandiView(m.id, m.publicId, m.nameEn, m.nameHi, m.district,
                   m.state, m.isActive, m.isAppDefault, m.standardSettingsVersion, m.standardSettingsPublishedAt,
                   m.standardSettingsEditedAt,
                   (select count(c) from StandardChargeRule c where c.mandiId = m.id and c.isActive = true and c.appliesTo = :purchase),
                   (select count(c) from StandardChargeRule c where c.mandiId = m.id and c.isActive = true and c.appliesTo = :sale),
                   (select count(f) from FirmMandi f where f.mandiId = m.id and f.isActive = true))
            from Mandi m""";

    @Query(VIEW + " order by m.isActive desc, lower(m.nameEn), m.id")
    List<AdminMandiView> findAllViews(@Param("purchase") ChargeAppliesTo purchase, @Param("sale") ChargeAppliesTo sale);

    @Query(VIEW + " where m.publicId = :publicId")
    Optional<AdminMandiView> findView(@Param("publicId") UUID publicId, @Param("purchase") ChargeAppliesTo purchase,
                                      @Param("sale") ChargeAppliesTo sale);

    @Query("select m from Mandi m where m.publicId = :publicId")
    Optional<Mandi> findByPublic(@Param("publicId") UUID publicId);

    @Query("select m from Mandi m where m.isAppDefault = true")
    Optional<Mandi> findAppDefault();

    @Query("""
            select count(m) > 0 from Mandi m
            where lower(m.nameEn) = lower(:name) and lower(coalesce(m.district, '')) = lower(:district)
              and lower(coalesce(m.state, '')) = lower(:state) and (:exceptId is null or m.id <> :exceptId)""")
    boolean nameTaken(@Param("name") String name, @Param("district") String district, @Param("state") String state,
                      @Param("exceptId") Long exceptId);
}
