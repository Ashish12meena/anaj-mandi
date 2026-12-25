package com.mandi.api.v1.role;

import java.net.URI;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.role.dto.request.ApplyFirmRoleRequest;
import com.mandi.api.v1.role.dto.request.FirmRoleRequest;
import com.mandi.api.v1.role.dto.response.FirmRoleListResponse;
import com.mandi.api.v1.role.dto.response.FirmRoleResponse;
import com.mandi.api.v1.role.mapper.FirmRoleApiMapper;
import com.mandi.application.port.in.ApplyFirmRoleUseCase;
import com.mandi.application.port.in.CreateFirmRoleUseCase;
import com.mandi.application.port.in.DeleteFirmRoleUseCase;
import com.mandi.application.port.in.ListFirmRolesUseCase;
import com.mandi.application.port.in.UpdateFirmRoleUseCase;
import com.mandi.application.port.in.dto.FirmRoleCommand;
import com.mandi.application.port.in.dto.FirmRoleResult;
import com.mandi.application.port.in.dto.FirmRolesQuery;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** The firm's roles: saved sets of permissions (docs/permissions-plan.md). Owner only. */
@RestController
@RequestMapping("/api/v1/firm-roles")
@Tag(name = "Firm roles")
public class FirmRoleController {

    private final ListFirmRolesUseCase list;
    private final CreateFirmRoleUseCase create;
    private final UpdateFirmRoleUseCase update;
    private final DeleteFirmRoleUseCase delete;
    private final ApplyFirmRoleUseCase apply;
    private final SessionAuth session;
    private final FirmRoleApiMapper mapper;

    public FirmRoleController(ListFirmRolesUseCase list, CreateFirmRoleUseCase create, UpdateFirmRoleUseCase update,
                              DeleteFirmRoleUseCase delete, ApplyFirmRoleUseCase apply, SessionAuth session,
                              FirmRoleApiMapper mapper) {
        this.list = list;
        this.create = create;
        this.update = update;
        this.delete = delete;
        this.apply = apply;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "The firm's roles with their ticks and how many users have each, and every permission there is")
    public ResponseEntity<ApiEnvelope<FirmRoleListResponse>> list(HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new FirmRolesQuery(userId, session.activeFirmId(http)))));
    }

    @PostMapping
    @Operation(summary = "Add a role (ROLE_NAME_TAKEN)")
    public ResponseEntity<ApiEnvelope<FirmRoleResponse>> create(@Valid @RequestBody FirmRoleRequest request,
                                                                HttpServletRequest http) {
        long userId = session.requireUserId();
        FirmRoleResult added = create.create(mapper.toCommand(request, userId, session.activeFirmId(http), null));
        return Responses.created(URI.create("/api/v1/firm-roles/" + added.id()), mapper.toResponse(added));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Rename a role and replace its ticks; users who have it keep theirs")
    public ResponseEntity<ApiEnvelope<FirmRoleResponse>> update(@PathVariable UUID id,
                                                                @Valid @RequestBody FirmRoleRequest request,
                                                                HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(update.update(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a role; its users keep their ticks and show no role")
    public ResponseEntity<Void> delete(@PathVariable UUID id, HttpServletRequest http) {
        long userId = session.requireUserId();
        delete.delete(new FirmRoleCommand(userId, session.activeFirmId(http), id));
        return Responses.noContent();
    }

    @PostMapping("/{id}/apply")
    @Operation(summary = "Copy the role's ticks onto the listed users; all must still have it (CONFLICT), else none change")
    public ResponseEntity<ApiEnvelope<FirmRoleResponse>> apply(@PathVariable UUID id,
                                                               @Valid @RequestBody ApplyFirmRoleRequest request,
                                                               HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(apply.apply(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }
}
