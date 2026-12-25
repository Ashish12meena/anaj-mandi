package com.mandi.api.v1.member.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MembershipStatus;

/**
 * @param status       INVITED until the person first signs in and sets their password
 * @param addedAt      when an owner added them; null for the owner who created the firm
 * @param lastActiveAt null = never used this firm
 * @param firmRole     the role last applied; null for an owner and for "No role"
 * @param customised   the ticks differ from that role's
 * @param permissions  a staff member's ticks; empty for an owner, who may do everything
 */
public record FirmMemberResponse(UUID id, String name, String mobile, MembershipRole role, MembershipStatus status,
                                 Instant addedAt, Instant lastActiveAt, boolean you, FirmRoleRef firmRole,
                                 boolean customised, List<String> permissions) {

    /** @param starterKey staff, buying_agent, accountant or godown_keeper for the roles every firm starts with; else null */
    public record FirmRoleRef(UUID id, String name, String starterKey) {
    }
}
