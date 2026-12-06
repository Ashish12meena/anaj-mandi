package com.mandi.api.v1.godown;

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
import com.mandi.api.v1.godown.dto.request.GodownRequest;
import com.mandi.api.v1.godown.dto.response.GodownListResponse;
import com.mandi.api.v1.godown.dto.response.GodownResponse;
import com.mandi.api.v1.godown.mapper.GodownApiMapper;
import com.mandi.application.port.in.CreateGodownUseCase;
import com.mandi.application.port.in.DeactivateGodownUseCase;
import com.mandi.application.port.in.ListGodownsUseCase;
import com.mandi.application.port.in.ReactivateGodownUseCase;
import com.mandi.application.port.in.SetDefaultGodownUseCase;
import com.mandi.application.port.in.UpdateGodownUseCase;
import com.mandi.application.port.in.dto.GodownCommand;
import com.mandi.application.port.in.dto.GodownResult;
import com.mandi.application.port.in.dto.GodownsQuery;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Godowns of the active firm (PRD 11.1). Any member can list them; only an owner changes them. */
@RestController
@RequestMapping("/api/v1/godowns")
@Tag(name = "Godowns")
public class GodownController {

    private final ListGodownsUseCase list;
    private final CreateGodownUseCase create;
    private final UpdateGodownUseCase update;
    private final SetDefaultGodownUseCase setDefault;
    private final DeactivateGodownUseCase deactivate;
    private final ReactivateGodownUseCase reactivate;
    private final SessionAuth session;
    private final GodownApiMapper mapper;

    public GodownController(ListGodownsUseCase list, CreateGodownUseCase create, UpdateGodownUseCase update,
                            SetDefaultGodownUseCase setDefault, DeactivateGodownUseCase deactivate,
                            ReactivateGodownUseCase reactivate, SessionAuth session, GodownApiMapper mapper) {
        this.list = list;
        this.create = create;
        this.update = update;
        this.setDefault = setDefault;
        this.deactivate = deactivate;
        this.reactivate = reactivate;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "All godowns (active first, the default first) with the stock each holds")
    public ResponseEntity<ApiEnvelope<GodownListResponse>> list(HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new GodownsQuery(userId, session.activeFirmId(http)))));
    }

    @PostMapping
    @Operation(summary = "Add a godown (owner only); names are unique in the firm, ignoring case")
    public ResponseEntity<ApiEnvelope<GodownResponse>> create(@Valid @RequestBody GodownRequest request,
                                                              HttpServletRequest http) {
        long userId = session.requireUserId();
        GodownResult created = create.create(mapper.toCreate(request, userId, session.activeFirmId(http)));
        return Responses.created(URI.create("/api/v1/godowns/" + created.id()), mapper.toResponse(created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Rename a godown or change its address (owner only)")
    public ResponseEntity<ApiEnvelope<GodownResponse>> update(@PathVariable UUID id,
                                                              @Valid @RequestBody GodownRequest request,
                                                              HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(update.update(mapper.toUpdate(request, userId, session.activeFirmId(http), id))));
    }

    @PutMapping("/{id}/default")
    @Operation(summary = "Make this active godown the default (owner only)")
    public ResponseEntity<ApiEnvelope<GodownResponse>> makeDefault(@PathVariable UUID id, HttpServletRequest http) {
        return Responses.ok(mapper.toResponse(setDefault.setDefault(command(id, http))));
    }

    @PostMapping("/{id}/deactivate")
    @Operation(summary = "Deactivate a godown (owner only); not the default, not while it holds stock")
    public ResponseEntity<ApiEnvelope<GodownResponse>> deactivate(@PathVariable UUID id, HttpServletRequest http) {
        return Responses.ok(mapper.toResponse(deactivate.deactivate(command(id, http))));
    }

    @PostMapping("/{id}/reactivate")
    @Operation(summary = "Reactivate a godown (owner only)")
    public ResponseEntity<ApiEnvelope<GodownResponse>> reactivate(@PathVariable UUID id, HttpServletRequest http) {
        return Responses.ok(mapper.toResponse(reactivate.reactivate(command(id, http))));
    }

    private GodownCommand command(UUID godownId, HttpServletRequest http) {
        long userId = session.requireUserId();
        return new GodownCommand(userId, session.activeFirmId(http), godownId);
    }
}
