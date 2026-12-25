package com.mandi.api.v1.member.mapper;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.member.dto.request.AddFirmMemberRequest;
import com.mandi.api.v1.member.dto.request.MemberPermissionsRequest;
import com.mandi.api.v1.member.dto.request.MemberRoleRequest;
import com.mandi.api.v1.member.dto.response.FirmMemberListResponse;
import com.mandi.api.v1.member.dto.response.FirmMemberResponse;
import com.mandi.application.port.in.dto.AddFirmMemberCommand;
import com.mandi.application.port.in.dto.ChangeMemberRoleCommand;
import com.mandi.application.port.in.dto.FirmMemberListResult;
import com.mandi.application.port.in.dto.FirmMemberResult;
import com.mandi.application.port.in.dto.SetMemberPermissionsCommand;
import com.mandi.domain.enums.Permission;

@Component
public class FirmMemberApiMapper {

    public AddFirmMemberCommand toCommand(AddFirmMemberRequest request, long actorUserId, Long firmId) {
        return new AddFirmMemberCommand(actorUserId, firmId, request.name(), request.mobile(), request.role(),
                request.firmRoleId());
    }

    public ChangeMemberRoleCommand toCommand(MemberRoleRequest request, long actorUserId, Long firmId, UUID memberId) {
        return new ChangeMemberRoleCommand(actorUserId, firmId, memberId, request.role());
    }

    public SetMemberPermissionsCommand toCommand(MemberPermissionsRequest request, long actorUserId, Long firmId, UUID memberId) {
        return new SetMemberPermissionsCommand(actorUserId, firmId, memberId, request.firmRoleId(), request.permissions());
    }

    public FirmMemberListResponse toResponse(FirmMemberListResult result) {
        return new FirmMemberListResponse(result.members().stream().map(this::toResponse).toList());
    }

    public FirmMemberResponse toResponse(FirmMemberResult m) {
        return new FirmMemberResponse(m.id(), m.name(), m.mobile(), m.role(), m.status(), m.addedAt(), m.lastActiveAt(), m.you(),
                m.firmRole() == null ? null : new FirmMemberResponse.FirmRoleRef(m.firmRole().id(), m.firmRole().name(),
                        m.firmRole().starterKey()),
                m.customised(), m.permissions().stream().sorted().map(Permission::key).toList());
    }
}
