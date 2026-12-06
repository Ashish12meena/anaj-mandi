package com.mandi.application.port.in.dto;

import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;

public record ChangeMemberRoleCommand(Long actorUserId, Long firmId, UUID memberId, MembershipRole role) {
}
