package com.mandi.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.application.port.out.CropView;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.settings.FirmCropDefault;

/** Reads from {@code crops}, {@code firm_crop_defaults} and {@code stock_balances}. */
public interface CropQueryRepository extends Repository<Crop, Long> {

    @Query("select c from Crop c where c.firmId is null order by c.isActive desc, lower(c.nameEn), c.id")
    List<Crop> findSystemCrops();

    @Query("select c from Crop c where c.firmId is null and c.publicId = :publicId")
    Optional<Crop> findSystem(@Param("publicId") UUID publicId);

    @Query("""
            select count(c) > 0 from Crop c
            where c.firmId is null and lower(c.nameEn) = lower(:name) and (:exceptId is null or c.id <> :exceptId)""")
    boolean systemNameTaken(@Param("name") String name, @Param("exceptId") Long exceptId);

    @Query("""
            select new com.mandi.application.port.out.CropView(c.id, c.publicId, c.firmId, c.nameEn, c.nameHi, c.isActive,
                   d.bagWeightKg)
            from Crop c left join FirmCropDefault d on d.cropId = c.id and d.firmId = :firmId
            where (c.firmId is null and c.isActive = true) or c.firmId = :firmId
            order by c.isActive desc, lower(c.nameEn), c.id""")
    List<CropView> findForFirm(@Param("firmId") Long firmId);

    @Query("""
            select new com.mandi.application.port.out.CropView(c.id, c.publicId, c.firmId, c.nameEn, c.nameHi, c.isActive,
                   d.bagWeightKg)
            from Crop c left join FirmCropDefault d on d.cropId = c.id and d.firmId = :firmId
            where c.publicId = :publicId and ((c.firmId is null and c.isActive = true) or c.firmId = :firmId)""")
    Optional<CropView> findForFirm(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    @Query("select c from Crop c where c.firmId = :firmId and c.id = :cropId")
    Optional<Crop> findOwn(@Param("firmId") Long firmId, @Param("cropId") Long cropId);

    @Query("""
            select count(c) > 0 from Crop c
            where lower(c.nameEn) = lower(:name) and ((c.firmId is null and c.isActive = true) or c.firmId = :firmId)
              and (:exceptId is null or c.id <> :exceptId)""")
    boolean nameTaken(@Param("firmId") Long firmId, @Param("name") String name, @Param("exceptId") Long exceptId);

    @Query("select d from FirmCropDefault d where d.firmId = :firmId and d.cropId = :cropId")
    Optional<FirmCropDefault> findBagWeight(@Param("firmId") Long firmId, @Param("cropId") Long cropId);

    @Query("select count(b) > 0 from StockBalance b where b.firmId = :firmId and b.cropId = :cropId and b.quantityKg > 0")
    boolean inStock(@Param("firmId") Long firmId, @Param("cropId") Long cropId);
}
