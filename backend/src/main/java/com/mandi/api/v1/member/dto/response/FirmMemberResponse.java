package com.mandi.api.v1.member.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MembershipStatus;

/**
 * @param status       INVITED until the person first signs in and sets their password
 * @param addedAt      when an owner added them; null for the owner who created the firm
 * @param lastActiveAt null = never used this firm
 */
public record FirmMemberResponse(UUID id, String name, String mobile, MembershipRole role, MembershipStatus status,
                                 Instant addedAt, Instant lastActiveAt, boolean you) {
}
