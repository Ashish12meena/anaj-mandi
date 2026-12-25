package com.mandi.application.service.firm;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.AddFirmMemberUseCase;
import com.mandi.application.port.in.ChangeMemberRoleUseCase;
import com.mandi.application.port.in.DeactivateMemberUseCase;
import com.mandi.application.port.in.ListFirmMembersUseCase;
import com.mandi.application.port.in.ReactivateMemberUseCase;
import com.mandi.application.port.in.SetMemberPermissionsUseCase;
import com.mandi.application.port.in.dto.AddFirmMemberCommand;
import com.mandi.application.port.in.dto.ChangeMemberRoleCommand;
import com.mandi.application.port.in.dto.FirmMemberCommand;
import com.mandi.application.port.in.dto.FirmMemberListResult;
import com.mandi.application.port.in.dto.FirmMemberResult;
import com.mandi.application.port.in.dto.FirmMembersQuery;
import com.mandi.application.port.in.dto.SetMemberPermissionsCommand;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.UserRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.FirmRole;
import com.mandi.domain.entity.identity.FirmMembership;
import com.mandi.domain.entity.identity.User;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MembershipStatus;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.policy.MobileNumber;
import com.mandi.domain.policy.StarterRoles;

/**
 * Settings -> Users (PRD 4.1 "Adding staff", 4.6). Only an owner sees and changes the list.
 *
 * <p>Adding someone with no account creates the account without a password and an
 * {@code invited} membership: the person verifies their number by OTP on first sign-in and sets
 * their own password (the owner never sees or sets it). Someone who already has an account is
 * added as an active member. Nobody changes their own access, and every change locks the firm row
 * and checks that an active owner is left, so two owners cannot remove each other at once.
 * Nothing is deleted: what a person did keeps their name.
 */
@Service
class FirmMemberService implements ListFirmMembersUseCase, AddFirmMemberUseCase, ChangeMemberRoleUseCase,
        DeactivateMemberUseCase, ReactivateMemberUseCase, SetMemberPermissionsUseCase {

    private static final String ENTITY = "firm_membership";
    private static final int MAX_NAME = 100;

    private final FirmRepositoryPort firms;
    private final UserRepositoryPort users;
    private final FirmAccess access;
    private final AuditRecorder audit;
    private final Clock clock;

    FirmMemberService(FirmRepositoryPort firms, UserRepositoryPort users, FirmAccess access, AuditRecorder audit,
                      Clock clock) {
        this.firms = firms;
        this.users = users;
        this.access = access;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public FirmMemberListResult list(FirmMembersQuery query) {
        access.requireOwner(query.firmId(), query.actorUserId());
        List<FirmMembership> memberships = firms.findMemberships(query.firmId());
        Map<Long, User> people = users.findAllById(memberships.stream().map(FirmMembership::getUserId).toList())
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));
        List<FirmRole> roles = firms.findRoles(query.firmId());
        List<FirmMemberResult> members = memberships.stream()
                .map(m -> toResult(m, people.get(m.getUserId()), query.actorUserId(), roles))
                .sorted(Comparator.comparing((FirmMemberResult r) -> r.status() == MembershipStatus.DEACTIVATED)
                        .thenComparing(r -> r.role() != MembershipRole.OWNER)
                        .thenComparing(r -> r.name().toLowerCase()))
                .toList();
        return new FirmMemberListResult(members);
    }

    @Override
    @Transactional
    public FirmMemberResult add(AddFirmMemberCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        access.lockForOwner(firmId, actor);

        List<FieldViolation> violations = new ArrayList<>();
        String mobile = MobileNumber.normalise(command.mobile()).orElse(null);
        if (mobile == null) {
            violations.add(new FieldViolation("mobile", FieldErrorCode.INVALID_FORMAT, "Enter a 10-digit Indian mobile number."));
        }
        String name = command.name() == null ? "" : command.name().strip().replaceAll("\\s+", " ");
        if (name.isEmpty()) {
            violations.add(new FieldViolation("name", FieldErrorCode.REQUIRED, "Enter the person's name."));
        } else if (name.length() > MAX_NAME) {
            violations.add(new FieldViolation("name", FieldErrorCode.TOO_LONG, "At most " + MAX_NAME + " characters."));
        }
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        MembershipRole role = command.role() == null ? MembershipRole.STAFF : command.role();

        Optional<User> existing = users.findByMobileForUpdate(mobile);
        User user;
        if (existing.isPresent()) {
            user = existing.get();
            if (firms.findMembershipOf(firmId, user.getId()).isPresent()) {
                throw ApiException.of(MandiErrorCode.MEMBER_ALREADY_ADDED);
            }
        } else {
            // No account yet: the person verifies the number and sets a password on first sign-in.
            user = new User();
            user.setMobile(mobile);
            user.setName(name);
            user = users.save(user);
        }

        Instant now = clock.instant();
        FirmMembership membership = new FirmMembership();
        membership.setFirmId(firmId);
        membership.setUserId(user.getId());
        membership.setRole(role);
        membership.setStatus(user.isMobileVerified() ? MembershipStatus.ACTIVE : MembershipStatus.INVITED);
        membership.setInvitedBy(actor);
        membership.setInvitedAt(now);
        membership.setCreatedBy(actor);
        if (role == MembershipRole.STAFF) {
            if (command.firmRoleId() == null) {
                applyStaffRole(membership);
            } else {
                FirmRole chosen = role(firmId, command.firmRoleId());
                membership.setFirmRoleId(chosen.getId());
                membership.setPermissions(chosen.getPermissions());
            }
        }
        membership = firms.saveMembership(membership);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("userId", user.getId());
        after.put("name", user.getName());
        after.put("role", role.name());
        after.put("status", membership.getStatus().name());
        if (role == MembershipRole.STAFF) {
            after.put("permissions", Ticks.text(membership.getPermissions()));
        }
        audit.record(firmId, actor, ENTITY, membership.getId(), AuditAction.CREATE, null, after, null);
        return toResult(membership, user, actor, firms.findRoles(firmId));
    }

    @Override
    @Transactional
    public FirmMemberResult changeRole(ChangeMemberRoleCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        access.lockForOwner(firmId, actor);
        if (command.role() == null) {
            throw ApiException.invalid(List.of(new FieldViolation("role", FieldErrorCode.REQUIRED, "Choose owner or staff.")));
        }
        FirmMembership m = changeable(firmId, actor, command.memberId());
        if (m.getRole() == command.role()) {
            return withUser(m, actor);
        }
        MembershipRole before = m.getRole();
        m.setRole(command.role());
        if (command.role() == MembershipRole.OWNER) {
            // Owners have everything: no ticks and no role are kept for them.
            m.setFirmRoleId(null);
            m.setPermissions(List.of());
        } else {
            applyStaffRole(m);
        }
        return save(m, actor, Map.of("role", before.name()), Map.of("role", command.role().name()));
    }

    /** The role's name and the ticks are saved together; the ticks are what the server checks. */
    @Override
    @Transactional
    public FirmMemberResult setPermissions(SetMemberPermissionsCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        access.lockForOwner(firmId, actor);
        FirmMembership m = changeable(firmId, actor, command.memberId());
        if (m.getRole() == MembershipRole.OWNER) {
            throw ApiException.of(MandiErrorCode.MEMBER_IS_OWNER);
        }
        List<FieldViolation> problems = new ArrayList<>();
        Set<Permission> ticks = Ticks.read(command.permissions(), problems);
        if (!problems.isEmpty()) {
            throw ApiException.invalid(problems);
        }
        FirmRole role = command.firmRoleId() == null ? null : role(firmId, command.firmRoleId());
        Long roleId = role == null ? null : role.getId();

        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();
        if (!Objects.equals(m.getFirmRoleId(), roleId)) {
            before.put("firmRole", roleName(m));
            after.put("firmRole", role == null ? null : role.getName());
        }
        if (!m.getPermissions().equals(ticks)) {
            before.put("permissions", Ticks.text(m.getPermissions()));
            after.put("permissions", Ticks.text(ticks));
        }
        if (after.isEmpty()) {
            return withUser(m, actor);
        }
        m.setFirmRoleId(roleId);
        m.setPermissions(ticks);
        return save(m, actor, before, after);
    }

    @Override
    @Transactional
    public FirmMemberResult deactivate(FirmMemberCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        access.lockForOwner(firmId, actor);
        FirmMembership m = changeable(firmId, actor, command.memberId());
        if (m.getStatus() == MembershipStatus.DEACTIVATED) {
            return withUser(m, actor);
        }
        MembershipStatus before = m.getStatus();
        m.setStatus(MembershipStatus.DEACTIVATED);
        return save(m, actor, Map.of("status", before.name()), Map.of("status", MembershipStatus.DEACTIVATED.name()));
    }

    @Override
    @Transactional
    public FirmMemberResult reactivate(FirmMemberCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        access.lockForOwner(firmId, actor);
        FirmMembership m = changeable(firmId, actor, command.memberId());
        if (m.getStatus() != MembershipStatus.DEACTIVATED) {
            return withUser(m, actor);
        }
        User user = users.findById(m.getUserId()).orElseThrow(() -> ApiException.of(MandiErrorCode.MEMBER_NOT_FOUND));
        // Never signed in yet: back to waiting for their first sign-in.
        MembershipStatus status = user.isMobileVerified() ? MembershipStatus.ACTIVE : MembershipStatus.INVITED;
        if (status == MembershipStatus.INVITED && m.getInvitedAt() == null) {
            m.setInvitedBy(actor);
            m.setInvitedAt(clock.instant());
        }
        m.setStatus(status);
        return save(m, actor, Map.of("status", MembershipStatus.DEACTIVATED.name()), Map.of("status", status.name()));
    }

    // ------------------------------------------------------------------ helpers

    /**
     * A new staff member, or an owner made staff, gets the firm's Staff role ticks: what staff could
     * do before permissions existed. If the owner deleted that role, the starter ticks are used and
     * no role is recorded ("No role").
     */
    private void applyStaffRole(FirmMembership m) {
        Optional<FirmRole> staff = firms.findStarterRole(m.getFirmId(), StarterRoles.STAFF.key());
        m.setFirmRoleId(staff.map(FirmRole::getId).orElse(null));
        m.setPermissions(staff.map(FirmRole::getPermissions).orElse(StarterRoles.STAFF.permissions()));
    }

    private FirmRole role(Long firmId, UUID roleId) {
        return firms.findRole(firmId, roleId).orElseThrow(() -> ApiException.of(MandiErrorCode.ROLE_NOT_FOUND));
    }

    private String roleName(FirmMembership m) {
        return firms.findRoles(m.getFirmId()).stream().filter(r -> r.getId().equals(m.getFirmRoleId()))
                .map(FirmRole::getName).findFirst().orElse(null);
    }

    private FirmMembership changeable(Long firmId, Long actor, UUID memberId) {
        if (memberId == null) {
            throw ApiException.of(MandiErrorCode.MEMBER_NOT_FOUND);
        }
        FirmMembership m = firms.findMembership(firmId, memberId)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.MEMBER_NOT_FOUND));
        if (m.getUserId().equals(actor)) {
            throw ApiException.of(MandiErrorCode.MEMBER_IS_YOU);
        }
        return m;
    }

    private FirmMemberResult save(FirmMembership m, Long actor, Map<String, Object> before, Map<String, Object> after) {
        m.setUpdatedBy(actor);
        FirmMembership saved = firms.saveMembership(m);
        boolean ownerLeft = firms.findMemberships(saved.getFirmId()).stream()
                .anyMatch(x -> x.getRole() == MembershipRole.OWNER && x.getStatus() == MembershipStatus.ACTIVE);
        if (!ownerLeft) {
            throw ApiException.of(MandiErrorCode.LAST_OWNER);
        }
        audit.record(saved.getFirmId(), actor, ENTITY, saved.getId(), AuditAction.UPDATE, before, after, null);
        return withUser(saved, actor);
    }

    private FirmMemberResult withUser(FirmMembership m, Long actor) {
        return toResult(m, users.findById(m.getUserId()).orElse(null), actor, firms.findRoles(m.getFirmId()));
    }

    private static FirmMemberResult toResult(FirmMembership m, User user, Long actor, List<FirmRole> roles) {
        FirmRole role = roles.stream().filter(r -> r.getId().equals(m.getFirmRoleId())).findFirst().orElse(null);
        return new FirmMemberResult(m.getPublicId(), user == null ? "" : user.getName(), user == null ? "" : user.getMobile(),
                m.getRole(), m.getStatus(), m.getInvitedAt(), m.getLastActiveAt(), m.getUserId().equals(actor),
                role == null ? null : new FirmMemberResult.FirmRoleRef(role.getPublicId(), role.getName(), role.getStarterKey()),
                role != null && !role.getPermissions().equals(m.getPermissions()), m.getPermissions());
    }
}
