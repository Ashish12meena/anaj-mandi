package com.mandi.api.v1.crop.mapper;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.crop.dto.request.BagWeightRequest;
import com.mandi.api.v1.crop.dto.request.CreateCropRequest;
import com.mandi.api.v1.crop.dto.request.UpdateCropRequest;
import com.mandi.api.v1.crop.dto.response.CropListResponse;
import com.mandi.api.v1.crop.dto.response.CropResponse;
import com.mandi.application.port.in.dto.CreateCropCommand;
import com.mandi.application.port.in.dto.CropListResult;
import com.mandi.application.port.in.dto.CropResult;
import com.mandi.application.port.in.dto.SetCropBagWeightCommand;
import com.mandi.application.port.in.dto.UpdateCropCommand;

@Component
public class CropApiMapper {

    public CreateCropCommand toCreate(CreateCropRequest r, long actorUserId, Long firmId) {
        return new CreateCropCommand(actorUserId, firmId, r.nameEn(), r.nameHi(), r.bagWeightKg());
    }

    public UpdateCropCommand toUpdate(UpdateCropRequest r, long actorUserId, Long firmId, UUID cropId) {
        return new UpdateCropCommand(actorUserId, firmId, cropId, r.nameEn(), r.nameHi());
    }

    public SetCropBagWeightCommand toBagWeight(BagWeightRequest r, long actorUserId, Long firmId, UUID cropId) {
        return new SetCropBagWeightCommand(actorUserId, firmId, cropId, r.bagWeightKg());
    }

    public CropListResponse toResponse(CropListResult result) {
        return new CropListResponse(result.myRole(), result.crops().stream().map(this::toResponse).toList());
    }

    public CropResponse toResponse(CropResult c) {
        return new CropResponse(c.id(), c.nameEn(), c.nameHi(), c.isSystem(), c.isActive(),
                c.bagWeightKg() == null ? null : c.bagWeightKg().toPlainString());
    }
}
