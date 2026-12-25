package com.mandi.application.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.settings.FirmCropDefault;

/** Crops (db/migration/V1_03__masters.sql) and a firm's bag weight per crop (firm_crop_defaults, 06_settings.sql). */
public interface CropRepositoryPort {

    /**
     * Saves and flushes, so a duplicate name fails here: throws CROP_NAME_TAKEN (index
     * crops_firm_name_uq, names compared without case) if another request took the name first.
     */
    Crop save(Crop crop);

    // ---- system crops: the platform administrator's list (PRD 4.8, 6)

    /**
     * Saves a system crop (firm_id null) and flushes: CROP_NAME_TAKEN (index crops_system_name_uq)
     * if another request took the name first.
     */
    Crop saveSystem(Crop crop);

    /** Every system crop, active or not; active first, then by English name. */
    List<Crop> findSystemCrops();

    Optional<Crop> findSystem(UUID cropPublicId);

    /** Another system crop (active or not) has this English name, ignoring case. */
    boolean systemNameTaken(String nameEn, Long exceptCropId);

    // ---- a firm's crops

    /** Active system crops and all of the firm's own crops; active first, then by English name. */
    List<CropView> findForFirm(long firmId);

    /** An active system crop or one of the firm's own crops (active or not). */
    Optional<CropView> findForFirm(long firmId, UUID cropPublicId);

    Optional<Crop> findOwn(long firmId, long cropId);

    /** True if an active system crop, or another of the firm's crops, has this English name (ignoring case). */
    boolean nameTaken(long firmId, String nameEn, Long exceptCropId);

    Optional<FirmCropDefault> findBagWeight(long firmId, long cropId);

    FirmCropDefault saveBagWeight(FirmCropDefault bagWeight);

    void deleteBagWeight(FirmCropDefault bagWeight);

    /** Crops by id, active or not: names for rules that point at them. */
    List<Crop> findAllById(Collection<Long> ids);

    /** Any godown of the firm holds this crop. */
    boolean inStock(long firmId, long cropId);
}
