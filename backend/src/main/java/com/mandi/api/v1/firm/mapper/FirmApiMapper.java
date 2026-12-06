package com.mandi.api.v1.firm.mapper;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.firm.dto.request.CreateFirmRequest;
import com.mandi.api.v1.firm.dto.response.FirmResponse;
import com.mandi.application.port.in.dto.CreateFirmCommand;
import com.mandi.application.port.in.dto.FirmCreatedResult;

@Component
public class FirmApiMapper {

    public CreateFirmCommand toCommand(CreateFirmRequest request, long actorUserId) {
        return new CreateFirmCommand(actorUserId, request.name(), request.ownerName(), request.mobile(),
                request.email(), request.address(), request.city(), request.district(), request.state(),
                request.pincode(), request.businessInfo(), request.mandiId());
    }

    public FirmResponse toResponse(FirmCreatedResult result) {
        return new FirmResponse(result.id(), result.name(), result.mandiNameEn(), result.mandiNameHi());
    }
}
