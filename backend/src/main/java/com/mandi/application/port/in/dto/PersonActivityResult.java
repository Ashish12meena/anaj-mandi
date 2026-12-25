package com.mandi.application.port.in.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MembershipStatus;

/**
 * What one person did in the period.
 *
 * @param memberId    their firm membership, as the audit log's person filter takes it
 * @param counts      only the kinds they have entries of
 * @param latestEntry their latest recorded action ever, not only in the period; null = none
 */
public record PersonActivityResult(UUID memberId, String name, MembershipRole role, MembershipStatus status,
                                   Instant latestEntry, List<ActivityCountResult> counts) {
}
