package com.mandi.api.v1.role.mapper;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.role.dto.request.ApplyFirmRoleRequest;
import com.mandi.api.v1.role.dto.request.FirmRoleRequest;
import com.mandi.api.v1.role.dto.response.FirmRoleListResponse;
import com.mandi.api.v1.role.dto.response.FirmRoleResponse;
import com.mandi.application.port.in.dto.ApplyFirmRoleCommand;
import com.mandi.application.port.in.dto.FirmRoleListResult;
import com.mandi.application.port.in.dto.FirmRoleResult;
import com.mandi.application.port.in.dto.SaveFirmRoleCommand;
import com.mandi.domain.enums.Permission;

@Component
public class FirmRoleApiMapper {

    private static final List<FirmRoleListResponse.Item> CATALOGUE = Arrays.stream(Permission.values())
            .map(p -> new FirmRoleListResponse.Item(p.key(), p.area(), p.requires() == null ? null : p.requires().key()))
            .toList();

    public SaveFirmRoleCommand toCommand(FirmRoleRequest request, long actorUserId, Long firmId, UUID roleId) {
        return new SaveFirmRoleCommand(actorUserId, firmId, roleId, request.name(), request.permissions());
    }

    public ApplyFirmRoleCommand toCommand(ApplyFirmRoleRequest request, long actorUserId, Long firmId, UUID roleId) {
        return new ApplyFirmRoleCommand(actorUserId, firmId, roleId, request.memberIds());
    }

    public FirmRoleListResponse toResponse(FirmRoleListResult result) {
        return new FirmRoleListResponse(result.roles().stream().map(this::toResponse).toList(), CATALOGUE);
    }

    public FirmRoleResponse toResponse(FirmRoleResult r) {
        return new FirmRoleResponse(r.id(), r.name(), r.starterKey(),
                r.permissions().stream().sorted().map(Permission::key).toList(), r.users());
    }
}
