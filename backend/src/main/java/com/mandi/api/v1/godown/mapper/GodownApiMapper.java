package com.mandi.api.v1.godown.mapper;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.godown.dto.request.GodownRequest;
import com.mandi.api.v1.godown.dto.response.GodownListResponse;
import com.mandi.api.v1.godown.dto.response.GodownResponse;
import com.mandi.application.port.in.dto.CreateGodownCommand;
import com.mandi.application.port.in.dto.GodownListResult;
import com.mandi.application.port.in.dto.GodownResult;
import com.mandi.application.port.in.dto.UpdateGodownCommand;

@Component
public class GodownApiMapper {

    public CreateGodownCommand toCreate(GodownRequest request, long actorUserId, Long firmId) {
        return new CreateGodownCommand(actorUserId, firmId, request.name(), request.address());
    }

    public UpdateGodownCommand toUpdate(GodownRequest request, long actorUserId, Long firmId, UUID godownId) {
        return new UpdateGodownCommand(actorUserId, firmId, godownId, request.name(), request.address());
    }

    public GodownListResponse toResponse(GodownListResult result) {
        return new GodownListResponse(result.godowns().stream().map(this::toResponse).toList());
    }

    public GodownResponse toResponse(GodownResult g) {
        return new GodownResponse(g.id(), g.name(), g.address(), g.isDefault(), g.isActive(),
                g.stock().stream().map(s -> new GodownResponse.Stock(s.cropId(), s.cropNameEn(), s.cropNameHi(),
                        s.quantityKg().toPlainString(), s.bagCount(), s.value().toPlainString())).toList(),
                g.stockValue() == null ? null : g.stockValue().toPlainString());
    }
}
