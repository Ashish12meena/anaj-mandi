package com.mandi.api.v1.member.mapper;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.member.dto.request.AddFirmMemberRequest;
import com.mandi.api.v1.member.dto.request.MemberRoleRequest;
import com.mandi.api.v1.member.dto.response.FirmMemberListResponse;
import com.mandi.api.v1.member.dto.response.FirmMemberResponse;
import com.mandi.application.port.in.dto.AddFirmMemberCommand;
import com.mandi.application.port.in.dto.ChangeMemberRoleCommand;
import com.mandi.application.port.in.dto.FirmMemberListResult;
import com.mandi.application.port.in.dto.FirmMemberResult;

@Component
public class FirmMemberApiMapper {

    public AddFirmMemberCommand toCommand(AddFirmMemberRequest request, long actorUserId, Long firmId) {
        return new AddFirmMemberCommand(actorUserId, firmId, request.name(), request.mobile(), request.role());
    }

    public ChangeMemberRoleCommand toCommand(MemberRoleRequest request, long actorUserId, Long firmId, UUID memberId) {
        return new ChangeMemberRoleCommand(actorUserId, firmId, memberId, request.role());
    }

    public FirmMemberListResponse toResponse(FirmMemberListResult result) {
        return new FirmMemberListResponse(result.members().stream().map(this::toResponse).toList());
    }

    public FirmMemberResponse toResponse(FirmMemberResult m) {
        return new FirmMemberResponse(m.id(), m.name(), m.mobile(), m.role(), m.status(), m.addedAt(), m.lastActiveAt(), m.you());
    }
}
