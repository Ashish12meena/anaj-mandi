package com.mandi.application.service.firm;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.Permission;

/**
 * Who may do what in a firm (docs/permissions-plan.md). An owner may do everything; a staff
 * member may do what is ticked for them, read afresh on every call. A firm the user is not an
 * active member of does not exist for them (FIRM_NOT_FOUND), even when their session still names
 * it. Call it inside the use case's transaction.
 */
@Service
public class FirmAccess {

    /** An active member and what they may do in the firm. */
    public record Member(MembershipRole role, Set<Permission> permissions) {

        public boolean can(Permission permission) {
            return permissions.contains(permission);
        }

        public boolean canAny(Permission... any) {
            return Arrays.stream(any).anyMatch(this::can);
        }
    }

    private final FirmRepositoryPort firms;

    FirmAccess(FirmRepositoryPort firms) {
        this.firms = firms;
    }

    /** Any active member: for what every member may read. NO_ACTIVE_FIRM when the session has no firm. */
    public MembershipRole roleOf(Long firmId, Long userId) {
        if (firmId == null) {
            throw ApiException.of(MandiErrorCode.NO_ACTIVE_FIRM);
        }
        return firms.findActiveRole(firmId, userId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
    }

    /** The member with their permissions, for a use case that shows more or less depending on them. */
    public Member member(Long firmId, Long userId) {
        MembershipRole role = roleOf(firmId, userId);
        Set<Permission> permissions = role == MembershipRole.OWNER ? EnumSet.allOf(Permission.class)
                : firms.findPermissions(firmId, userId);
        return new Member(role, Collections.unmodifiableSet(permissions));
    }

    /** The member, who must have this permission (PERMISSION_REQUIRED). */
    public Member require(Long firmId, Long userId, Permission permission) {
        return requireAny(firmId, userId, permission);
    }

    /** The member, who must have at least one of these: a read that several screens share. */
    public Member requireAny(Long firmId, Long userId, Permission... anyOf) {
        Member member = member(firmId, userId);
        if (!member.canAny(anyOf)) {
            throw refused(anyOf);
        }
        return member;
    }

    /** PERMISSION_REQUIRED, naming what is missing. */
    public static ApiException refused(Permission... anyOf) {
        return ApiException.of(MandiErrorCode.PERMISSION_REQUIRED, "You do not have permission for this. Needed: "
                + Arrays.stream(anyOf).map(Permission::key).collect(Collectors.joining(" or ")) + ".");
    }

    /** Users, roles and permissions are the owner's only; no permission gives them to staff. */
    public void requireOwner(Long firmId, Long userId) {
        if (roleOf(firmId, userId) != MembershipRole.OWNER) {
            throw ApiException.of(MandiErrorCode.OWNER_ONLY);
        }
    }

    /**
     * Owner check, then the firm row lock, then the check again: it may have changed while waiting. Every
     * change to users and roles takes it, so they are made one at a time.
     */
    public void lockForOwner(Long firmId, Long userId) {
        requireOwner(firmId, userId);
        firms.lockFirm(firmId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
        requireOwner(firmId, userId);
    }
}
