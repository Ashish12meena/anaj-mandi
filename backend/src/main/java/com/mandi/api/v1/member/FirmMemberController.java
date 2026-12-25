package com.mandi.api.v1.member;

import java.net.URI;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.member.dto.request.AddFirmMemberRequest;
import com.mandi.api.v1.member.dto.request.MemberPermissionsRequest;
import com.mandi.api.v1.member.dto.request.MemberRoleRequest;
import com.mandi.api.v1.member.dto.response.FirmMemberListResponse;
import com.mandi.api.v1.member.dto.response.FirmMemberResponse;
import com.mandi.api.v1.member.mapper.FirmMemberApiMapper;
import com.mandi.application.port.in.AddFirmMemberUseCase;
import com.mandi.application.port.in.ChangeMemberRoleUseCase;
import com.mandi.application.port.in.DeactivateMemberUseCase;
import com.mandi.application.port.in.ListFirmMembersUseCase;
import com.mandi.application.port.in.ReactivateMemberUseCase;
import com.mandi.application.port.in.SetMemberPermissionsUseCase;
import com.mandi.application.port.in.dto.FirmMemberCommand;
import com.mandi.application.port.in.dto.FirmMemberResult;
import com.mandi.application.port.in.dto.FirmMembersQuery;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** The people with access to the active firm (PRD 4.1 "Adding staff", 4.6). Owner only. */
@RestController
@RequestMapping("/api/v1/firm-users")
@Tag(name = "Firm users")
public class FirmMemberController {

    private final ListFirmMembersUseCase list;
    private final AddFirmMemberUseCase add;
    private final ChangeMemberRoleUseCase changeRole;
    private final DeactivateMemberUseCase deactivate;
    private final ReactivateMemberUseCase reactivate;
    private final SetMemberPermissionsUseCase setPermissions;
    private final SessionAuth session;
    private final FirmMemberApiMapper mapper;

    public FirmMemberController(ListFirmMembersUseCase list, AddFirmMemberUseCase add, ChangeMemberRoleUseCase changeRole,
                                DeactivateMemberUseCase deactivate, ReactivateMemberUseCase reactivate,
                                SetMemberPermissionsUseCase setPermissions, SessionAuth session, FirmMemberApiMapper mapper) {
        this.list = list;
        this.add = add;
        this.changeRole = changeRole;
        this.deactivate = deactivate;
        this.reactivate = reactivate;
        this.setPermissions = setPermissions;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "Everyone with access to the firm: role, status, last active")
    public ResponseEntity<ApiEnvelope<FirmMemberListResponse>> list(HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new FirmMembersQuery(userId, session.activeFirmId(http)))));
    }

    @PostMapping
    @Operation(summary = "Add a person by name and mobile number; without an account they set it up on first sign-in")
    public ResponseEntity<ApiEnvelope<FirmMemberResponse>> add(@Valid @RequestBody AddFirmMemberRequest request,
                                                               HttpServletRequest http) {
        long userId = session.requireUserId();
        FirmMemberResult added = add.add(mapper.toCommand(request, userId, session.activeFirmId(http)));
        return Responses.created(URI.create("/api/v1/firm-users/" + added.id()), mapper.toResponse(added));
    }

    @PutMapping("/{id}/role")
    @Operation(summary = "Make a member an owner or staff; not yourself, and an active owner must remain")
    public ResponseEntity<ApiEnvelope<FirmMemberResponse>> changeRole(@PathVariable UUID id,
                                                                      @Valid @RequestBody MemberRoleRequest request,
                                                                      HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(changeRole.changeRole(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }

    @PutMapping("/{id}/permissions")
    @Operation(summary = "Replace a staff member's role and ticks (MEMBER_IS_OWNER, MEMBER_IS_YOU, ROLE_NOT_FOUND); applies to their next action")
    public ResponseEntity<ApiEnvelope<FirmMemberResponse>> setPermissions(@PathVariable UUID id,
                                                                          @Valid @RequestBody MemberPermissionsRequest request,
                                                                          HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(setPermissions.setPermissions(
                mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }

    @PostMapping("/{id}/deactivate")
    @Operation(summary = "End a member's access to the firm; not yourself, and an active owner must remain")
    public ResponseEntity<ApiEnvelope<FirmMemberResponse>> deactivate(@PathVariable UUID id, HttpServletRequest http) {
        return Responses.ok(mapper.toResponse(deactivate.deactivate(command(id, http))));
    }

    @PostMapping("/{id}/reactivate")
    @Operation(summary = "Give a deactivated member their access back")
    public ResponseEntity<ApiEnvelope<FirmMemberResponse>> reactivate(@PathVariable UUID id, HttpServletRequest http) {
        return Responses.ok(mapper.toResponse(reactivate.reactivate(command(id, http))));
    }

    private FirmMemberCommand command(UUID memberId, HttpServletRequest http) {
        long userId = session.requireUserId();
        return new FirmMemberCommand(userId, session.activeFirmId(http), memberId);
    }
}
