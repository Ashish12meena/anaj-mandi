package com.mandi.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.application.port.out.GodownStockView;
import com.mandi.domain.entity.firm.Godown;

/** Reads from {@code godowns} and {@code stock_balances}. */
public interface GodownQueryRepository extends Repository<Godown, Long> {

    @Query("""
            select g from Godown g
            where g.firmId = :firmId
            order by g.isActive desc, g.isDefault desc, lower(g.name), g.id""")
    List<Godown> findAll(@Param("firmId") Long firmId);

    @Query("""
            select g from Godown g
            where g.firmId = :firmId and g.isActive = true
            order by g.isDefault desc, lower(g.name), g.id""")
    List<Godown> findActive(@Param("firmId") Long firmId);

    @Query("select g from Godown g where g.firmId = :firmId and g.publicId = :publicId")
    Optional<Godown> findByPublicId(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from Godown g where g.firmId = :firmId and g.publicId = :publicId")
    Optional<Godown> findByPublicIdForUpdate(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    @Query("""
            select count(g) > 0 from Godown g
            where g.firmId = :firmId and lower(g.name) = lower(:name) and (:exceptId is null or g.id <> :exceptId)""")
    boolean nameTaken(@Param("firmId") Long firmId, @Param("name") String name, @Param("exceptId") Long exceptId);

    @Query("""
            select new com.mandi.application.port.out.GodownStockView(b.godownId, c.publicId, c.nameEn, c.nameHi,
                   b.quantityKg, b.bagCount, b.totalValue)
            from StockBalance b, Crop c
            where c.id = b.cropId and b.firmId = :firmId and b.quantityKg > 0
            order by c.nameEn""")
    List<GodownStockView> findStock(@Param("firmId") Long firmId);

    @Query("select count(b) > 0 from StockBalance b where b.firmId = :firmId and b.godownId = :godownId and b.quantityKg > 0")
    boolean holdsStock(@Param("firmId") Long firmId, @Param("godownId") Long godownId);
}
