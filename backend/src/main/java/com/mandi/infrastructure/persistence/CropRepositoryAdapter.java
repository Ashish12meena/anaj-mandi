package com.mandi.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.CropView;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.settings.FirmCropDefault;
import com.mandi.infrastructure.persistence.jpa.CropCommandRepository;
import com.mandi.infrastructure.persistence.jpa.CropQueryRepository;
import com.mandi.infrastructure.persistence.jpa.FirmCropDefaultCommandRepository;

@Component
class CropRepositoryAdapter implements CropRepositoryPort {

    private static final String NAME_INDEX = "crops_firm_name_uq";
    private static final String SYSTEM_NAME_INDEX = "crops_system_name_uq";

    private final CropCommandRepository crops;
    private final FirmCropDefaultCommandRepository bagWeights;
    private final CropQueryRepository query;

    CropRepositoryAdapter(CropCommandRepository crops, FirmCropDefaultCommandRepository bagWeights,
                          CropQueryRepository query) {
        this.crops = crops;
        this.bagWeights = bagWeights;
        this.query = query;
    }

    @Override
    public Crop save(Crop crop) {
        Objects.requireNonNull(crop.getFirmId(), "firmId (a firm saves only its own crops)");
        try {
            return crops.saveAndFlush(crop);
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(NAME_INDEX)) {
                throw ApiException.of(MandiErrorCode.CROP_NAME_TAKEN, e);
            }
            throw e;
        }
    }

    @Override
    public Crop saveSystem(Crop crop) {
        if (crop.getFirmId() != null) {
            throw new IllegalArgumentException("saveSystem saves system crops only (firm_id null)");
        }
        try {
            return crops.saveAndFlush(crop);
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(SYSTEM_NAME_INDEX)) {
                throw ApiException.of(MandiErrorCode.CROP_NAME_TAKEN, e);
            }
            throw e;
        }
    }

    @Override
    public List<Crop> findSystemCrops() {
        return query.findSystemCrops();
    }

    @Override
    public Optional<Crop> findSystem(UUID cropPublicId) {
        return query.findSystem(Objects.requireNonNull(cropPublicId, "cropPublicId"));
    }

    @Override
    public boolean systemNameTaken(String nameEn, Long exceptCropId) {
        return query.systemNameTaken(nameEn, exceptCropId);
    }

    @Override
    public List<CropView> findForFirm(long firmId) {
        return query.findForFirm(firmId);
    }

    @Override
    public Optional<CropView> findForFirm(long firmId, UUID cropPublicId) {
        return query.findForFirm(firmId, Objects.requireNonNull(cropPublicId, "cropPublicId"));
    }

    @Override
    public Optional<Crop> findOwn(long firmId, long cropId) {
        return query.findOwn(firmId, cropId);
    }

    @Override
    public boolean nameTaken(long firmId, String nameEn, Long exceptCropId) {
        return query.nameTaken(firmId, nameEn, exceptCropId);
    }

    @Override
    public Optional<FirmCropDefault> findBagWeight(long firmId, long cropId) {
        return query.findBagWeight(firmId, cropId);
    }

    @Override
    public FirmCropDefault saveBagWeight(FirmCropDefault bagWeight) {
        Objects.requireNonNull(bagWeight.getFirmId(), "firmId");
        return bagWeights.saveAndFlush(bagWeight);
    }

    @Override
    public void deleteBagWeight(FirmCropDefault bagWeight) {
        bagWeights.delete(bagWeight);
        bagWeights.flush();
    }

    @Override
    public List<Crop> findAllById(Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : crops.findAllById(ids);
    }

    @Override
    public boolean inStock(long firmId, long cropId) {
        return query.inStock(firmId, cropId);
    }
}
