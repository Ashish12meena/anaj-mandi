package com.mandi.application.service.firm;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.ApplyFirmRoleUseCase;
import com.mandi.application.port.in.CreateFirmRoleUseCase;
import com.mandi.application.port.in.DeleteFirmRoleUseCase;
import com.mandi.application.port.in.ListFirmRolesUseCase;
import com.mandi.application.port.in.UpdateFirmRoleUseCase;
import com.mandi.application.port.in.dto.ApplyFirmRoleCommand;
import com.mandi.application.port.in.dto.FirmRoleCommand;
import com.mandi.application.port.in.dto.FirmRoleListResult;
import com.mandi.application.port.in.dto.FirmRoleResult;
import com.mandi.application.port.in.dto.FirmRolesQuery;
import com.mandi.application.port.in.dto.SaveFirmRoleCommand;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.FirmRole;
import com.mandi.domain.entity.identity.FirmMembership;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MembershipStatus;
import com.mandi.domain.enums.Permission;

/**
 * Settings -> Roles (docs/permissions-plan.md). Only an owner sees and changes them.
 *
 * <p>A role is a preset, copied and not linked: changing or deleting it leaves its users' ticks as
 * they are. {@link #apply} is the one way a role reaches the users who already have it. Changes
 * take the same firm lock as Settings -> Users.
 */
@Service
class FirmRoleService implements ListFirmRolesUseCase, CreateFirmRoleUseCase, UpdateFirmRoleUseCase,
        DeleteFirmRoleUseCase, ApplyFirmRoleUseCase {

    private static final String ENTITY = "firm_role";
    private static final String MEMBERSHIP = "firm_membership";
    private static final int MAX_NAME = 60;

    private final FirmRepositoryPort firms;
    private final FirmAccess access;
    private final AuditRecorder audit;

    FirmRoleService(FirmRepositoryPort firms, FirmAccess access, AuditRecorder audit) {
        this.firms = firms;
        this.access = access;
        this.audit = audit;
    }

    @Override
    @Transactional(readOnly = true)
    public FirmRoleListResult list(FirmRolesQuery query) {
        access.requireOwner(query.firmId(), query.actorUserId());
        List<FirmMembership> members = firms.findMemberships(query.firmId());
        return new FirmRoleListResult(firms.findRoles(query.firmId()).stream().map(r -> toResult(r, members)).toList());
    }

    @Override
    @Transactional
    public FirmRoleResult create(SaveFirmRoleCommand command) {
        Long firmId = command.firmId();
        access.lockForOwner(firmId, command.actorUserId());
        Input in = valid(command, null);
        FirmRole role = new FirmRole();
        role.setFirmId(firmId);
        role.setName(in.name());
        role.setPermissions(in.ticks());
        role.setCreatedBy(command.actorUserId());
        role = firms.saveRole(role);
        audit.record(firmId, command.actorUserId(), ENTITY, role.getId(), AuditAction.CREATE, null, values(role), null);
        return toResult(role, List.of());
    }

    @Override
    @Transactional
    public FirmRoleResult update(SaveFirmRoleCommand command) {
        Long firmId = command.firmId();
        access.lockForOwner(firmId, command.actorUserId());
        FirmRole role = role(firmId, command.roleId());
        Input in = valid(command, role);
        Map<String, Object> was = values(role);
        role.setName(in.name());
        role.setPermissions(in.ticks());
        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();
        values(role).forEach((field, value) -> {
            if (!Objects.equals(was.get(field), value)) {
                before.put(field, was.get(field));
                after.put(field, value);
            }
        });
        if (!after.isEmpty()) {
            role.setUpdatedBy(command.actorUserId());
            role = firms.saveRole(role);
            audit.record(firmId, command.actorUserId(), ENTITY, role.getId(), AuditAction.UPDATE, before, after, null);
        }
        return toResult(role, firms.findMemberships(firmId));
    }

    @Override
    @Transactional
    public void delete(FirmRoleCommand command) {
        Long firmId = command.firmId();
        access.lockForOwner(firmId, command.actorUserId());
        FirmRole role = role(firmId, command.roleId());
        for (FirmMembership m : firms.findMemberships(firmId)) {
            if (role.getId().equals(m.getFirmRoleId())) {
                m.setFirmRoleId(null);
                m.setUpdatedBy(command.actorUserId());
                firms.saveMembership(m);
            }
        }
        Map<String, Object> before = values(role);
        long id = role.getId();
        firms.deleteRole(role);
        audit.record(firmId, command.actorUserId(), ENTITY, id, AuditAction.DELETE, before, null, null);
    }

    /** All or none: CONFLICT when someone in the list no longer has this role, so nobody is changed unseen. */
    @Override
    @Transactional
    public FirmRoleResult apply(ApplyFirmRoleCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        access.lockForOwner(firmId, actor);
        FirmRole role = role(firmId, command.roleId());
        if (command.memberIds() == null || command.memberIds().isEmpty()) {
            throw ApiException.invalid(List.of(new FieldViolation("memberIds", FieldErrorCode.REQUIRED, "Choose who to change.")));
        }
        Set<UUID> agreed = new HashSet<>(command.memberIds());
        List<FirmMembership> members = firms.findMemberships(firmId);
        List<FirmMembership> chosen = members.stream()
                .filter(m -> agreed.contains(m.getPublicId()) && m.getRole() == MembershipRole.STAFF
                        && role.getId().equals(m.getFirmRoleId()))
                .toList();
        if (chosen.size() != agreed.size()) {
            throw ApiException.of(MandiErrorCode.CONFLICT);
        }
        Set<Permission> ticks = role.getPermissions();
        for (FirmMembership m : chosen) {
            if (m.getPermissions().equals(ticks)) {
                continue;
            }
            Map<String, Object> before = Map.of("permissions", Ticks.text(m.getPermissions()));
            m.setPermissions(ticks);
            m.setUpdatedBy(actor);
            firms.saveMembership(m);
            audit.record(firmId, actor, MEMBERSHIP, m.getId(), AuditAction.UPDATE, before,
                    Map.of("permissions", Ticks.text(ticks)), null);
        }
        return toResult(role, members);
    }

    // ------------------------------------------------------------------ helpers

    private record Input(String name, Set<Permission> ticks) {
    }

    /** The name, tidied and not used by another role of the firm, and the ticks. */
    private Input valid(SaveFirmRoleCommand command, FirmRole current) {
        List<FieldViolation> problems = new ArrayList<>();
        String name = command.name() == null ? "" : command.name().strip().replaceAll("\\s+", " ");
        if (name.isEmpty()) {
            problems.add(new FieldViolation("name", FieldErrorCode.REQUIRED, "Enter the role's name."));
        } else if (name.length() > MAX_NAME) {
            problems.add(new FieldViolation("name", FieldErrorCode.TOO_LONG, "At most " + MAX_NAME + " characters."));
        }
        Set<Permission> ticks = Ticks.read(command.permissions(), problems);
        if (!problems.isEmpty()) {
            throw ApiException.invalid(problems);
        }
        boolean taken = firms.findRoles(command.firmId()).stream()
                .anyMatch(r -> (current == null || !r.getId().equals(current.getId())) && r.getName().equalsIgnoreCase(name));
        if (taken) {
            throw ApiException.of(MandiErrorCode.ROLE_NAME_TAKEN);
        }
        return new Input(name, ticks);
    }

    private FirmRole role(Long firmId, UUID roleId) {
        return firms.findRole(firmId, roleId).orElseThrow(() -> ApiException.of(MandiErrorCode.ROLE_NOT_FOUND));
    }

    private static Map<String, Object> values(FirmRole role) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", role.getName());
        map.put("permissions", Ticks.text(role.getPermissions()));
        return map;
    }

    private static FirmRoleResult toResult(FirmRole role, List<FirmMembership> members) {
        long users = members.stream().filter(m -> role.getId().equals(m.getFirmRoleId())
                && m.getStatus() != MembershipStatus.DEACTIVATED).count();
        return new FirmRoleResult(role.getPublicId(), role.getName(), role.getStarterKey(), role.getPermissions(), users);
    }
}
