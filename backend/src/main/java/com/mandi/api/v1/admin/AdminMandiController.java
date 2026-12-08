package com.mandi.api.v1.admin;

import java.net.URI;
import java.util.List;
import java.util.UUID;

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
import com.mandi.api.v1.admin.dto.request.AppDefaultMandiRequest;
import com.mandi.api.v1.admin.dto.request.MandiRequest;
import com.mandi.api.v1.admin.dto.response.AdminMandiDetailResponse;
import com.mandi.api.v1.admin.dto.response.AdminMandiResponse;
import com.mandi.api.v1.admin.mapper.AdminApiMapper;
import com.mandi.application.port.in.CreateMandiUseCase;
import com.mandi.application.port.in.GetAdminMandiUseCase;
import com.mandi.application.port.in.ListAdminMandisUseCase;
import com.mandi.application.port.in.SetAppDefaultMandiUseCase;
import com.mandi.application.port.in.SetMandiActiveUseCase;
import com.mandi.application.port.in.UpdateMandiUseCase;
import com.mandi.application.port.in.dto.AdminMandiQuery;
import com.mandi.application.port.in.dto.AdminMandiResult;
import com.mandi.application.port.in.dto.AdminQuery;
import com.mandi.application.port.in.dto.SetAppDefaultMandiCommand;
import com.mandi.application.port.in.dto.SetMandiActiveCommand;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.common.web.Idempotent;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Supported mandis and the app default mandi, kept by the platform administrator (PRD 4.8, 5.1). */
@RestController
@RequestMapping("/api/v1/admin/mandis")
@Tag(name = "Admin")
public class AdminMandiController {

    private final ListAdminMandisUseCase list;
    private final GetAdminMandiUseCase get;
    private final CreateMandiUseCase create;
    private final UpdateMandiUseCase update;
    private final SetMandiActiveUseCase setActive;
    private final SetAppDefaultMandiUseCase setAppDefault;
    private final SessionAuth session;
    private final AdminApiMapper mapper;

    public AdminMandiController(ListAdminMandisUseCase list, GetAdminMandiUseCase get, CreateMandiUseCase create,
                                UpdateMandiUseCase update, SetMandiActiveUseCase setActive,
                                SetAppDefaultMandiUseCase setAppDefault, SessionAuth session, AdminApiMapper mapper) {
        this.list = list;
        this.get = get;
        this.create = create;
        this.update = update;
        this.setActive = setActive;
        this.setAppDefault = setAppDefault;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "Every supported mandi, active first, with charge counts and the firms using it")
    public ResponseEntity<ApiEnvelope<List<AdminMandiResponse>>> list() {
        return Responses.ok(list.list(new AdminQuery(session.requireUserId())).stream().map(mapper::toResponse).toList());
    }

    @GetMapping("/{id}")
    @Operation(summary = "One supported mandi with its current standard settings")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> get(@PathVariable UUID id) {
        return Responses.ok(mapper.toResponse(get.get(new AdminMandiQuery(session.requireUserId(), id))));
    }

    @PostMapping
    @Idempotent
    @Operation(summary = "Add a supported mandi; English name, district and state required and together unique (MANDI_NAME_TAKEN)")
    public ResponseEntity<ApiEnvelope<AdminMandiResponse>> create(@Valid @RequestBody MandiRequest request) {
        AdminMandiResult created = create.create(mapper.toCommand(request, session.requireUserId(), null));
        return Responses.created(URI.create("/api/v1/admin/mandis/" + created.id()), mapper.toResponse(created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change a mandi's name, Hindi name, district or state")
    public ResponseEntity<ApiEnvelope<AdminMandiResponse>> update(@PathVariable UUID id, @Valid @RequestBody MandiRequest request) {
        return Responses.ok(mapper.toResponse(update.update(mapper.toCommand(request, session.requireUserId(), id))));
    }

    @PostMapping("/{id}/deactivate")
    @Operation(summary = "New firms can no longer choose the mandi; firms that have it keep it (not the app default)")
    public ResponseEntity<ApiEnvelope<AdminMandiResponse>> deactivate(@PathVariable UUID id) {
        return Responses.ok(mapper.toResponse(setActive.setActive(new SetMandiActiveCommand(session.requireUserId(), id, false))));
    }

    @PostMapping("/{id}/reactivate")
    @Operation(summary = "Firms can choose the mandi again")
    public ResponseEntity<ApiEnvelope<AdminMandiResponse>> reactivate(@PathVariable UUID id) {
        return Responses.ok(mapper.toResponse(setActive.setActive(new SetMandiActiveCommand(session.requireUserId(), id, true))));
    }

    @PutMapping("/app-default")
    @Operation(summary = "Choose the app default mandi (active and with standard charges)")
    public ResponseEntity<ApiEnvelope<AdminMandiResponse>> appDefault(@Valid @RequestBody AppDefaultMandiRequest request) {
        return Responses.ok(mapper.toResponse(setAppDefault.setAppDefault(
                new SetAppDefaultMandiCommand(session.requireUserId(), request.mandiId()))));
    }
}
