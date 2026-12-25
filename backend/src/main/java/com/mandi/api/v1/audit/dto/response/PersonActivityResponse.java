package com.mandi.api.v1.audit.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MembershipStatus;

/**
 * @param memberId    for {@code GET /audit-log?memberId=}
 * @param latestEntry their latest recorded action ever; null = none
 * @param counts      only the kinds they have entries of
 */
public record PersonActivityResponse(UUID memberId, String name, MembershipRole role, MembershipStatus status,
                                     Instant latestEntry, List<ActivityCountResponse> counts) {
}
