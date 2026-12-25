package com.mandi.application.port.in.dto;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MembershipStatus;
import com.mandi.domain.enums.Permission;

/**
 * One person's access to the firm.
 *
 * @param id           the membership's public id
 * @param mobile       normalised, e.g. +919876543210
 * @param status       INVITED until the person first signs in and sets their password
 * @param addedAt      when an owner added them; null for the owner who created the firm
 * @param lastActiveAt last time they used this firm; null = never
 * @param you          this is the reader's own membership
 * @param firmRole     the role whose ticks were last applied; null for an owner and for "No role"
 * @param customised   the ticks differ from that role's
 * @param permissions  a staff member's ticks; empty for an owner, who may do everything
 */
public record FirmMemberResult(UUID id, String name, String mobile, MembershipRole role, MembershipStatus status,
                               Instant addedAt, Instant lastActiveAt, boolean you, FirmRoleRef firmRole, boolean customised,
                               Set<Permission> permissions) {

    /** @param starterKey set for the four starter roles, so the screen can translate the name */
    public record FirmRoleRef(UUID id, String name, String starterKey) {
    }
}
