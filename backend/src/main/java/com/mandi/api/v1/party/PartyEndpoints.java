package com.mandi.api.v1.party;

import java.net.URI;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.party.dto.request.PartyRequest;
import com.mandi.api.v1.party.dto.response.PartyListResponse;
import com.mandi.api.v1.party.dto.response.PartyResponse;
import com.mandi.api.v1.party.mapper.PartyApiMapper;
import com.mandi.application.port.in.CreatePartyUseCase;
import com.mandi.application.port.in.DeactivatePartyUseCase;
import com.mandi.application.port.in.GetPartyUseCase;
import com.mandi.application.port.in.ListPartiesUseCase;
import com.mandi.application.port.in.ReactivatePartyUseCase;
import com.mandi.application.port.in.UpdatePartyUseCase;
import com.mandi.application.port.in.dto.PartiesQuery;
import com.mandi.application.port.in.dto.PartyCommand;
import com.mandi.application.port.in.dto.PartyQuery;
import com.mandi.application.port.in.dto.PartyResult;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.domain.enums.PartyType;

import io.swagger.v3.oas.annotations.Operation;

/**
 * The endpoints farmers and clients share (PRD 7): list, read, add, edit, deactivate, reactivate.
 * Each subclass is a controller for one party type under its own path. Owner and staff alike.
 */
abstract class PartyEndpoints {

    private final PartyType type;
    private final String basePath;
    private final PartyUseCases useCases;
    private final SessionAuth session;
    private final PartyApiMapper mapper;

    PartyEndpoints(PartyType type, String basePath, PartyUseCases useCases, SessionAuth session, PartyApiMapper mapper) {
        this.type = type;
        this.basePath = basePath;
        this.useCases = useCases;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "All of them, active or not, by name, with balance and last activity")
    public ResponseEntity<ApiEnvelope<PartyListResponse>> list(HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(useCases.list().list(new PartiesQuery(userId, session.activeFirmId(http), type))));
    }

    @GetMapping("/{id}")
    @Operation(summary = "One, with balance and last activity (PARTY_NOT_FOUND for another firm's or the other type's id)")
    public ResponseEntity<ApiEnvelope<PartyResponse>> get(@PathVariable UUID id, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(useCases.get().get(new PartyQuery(userId, session.activeFirmId(http), type, id))));
    }

    @PostMapping
    @Operation(summary = "Add; only the name is required, a mobile number another record uses is allowed")
    public ResponseEntity<ApiEnvelope<PartyResponse>> create(@Valid @RequestBody PartyRequest request,
                                                             HttpServletRequest http) {
        long userId = session.requireUserId();
        PartyResult created = useCases.create().create(mapper.toCreate(request, userId, session.activeFirmId(http), type));
        return Responses.created(URI.create(basePath + "/" + created.id()), mapper.toResponse(created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change the details")
    public ResponseEntity<ApiEnvelope<PartyResponse>> update(@PathVariable UUID id,
                                                             @Valid @RequestBody PartyRequest request,
                                                             HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(useCases.update().update(
                mapper.toUpdate(request, userId, session.activeFirmId(http), type, id))));
    }

    @PostMapping("/{id}/deactivate")
    @Operation(summary = "Hide from selection lists, keeping the history; not while a balance is open (PARTY_HAS_BALANCE)")
    public ResponseEntity<ApiEnvelope<PartyResponse>> deactivate(@PathVariable UUID id, HttpServletRequest http) {
        return Responses.ok(mapper.toResponse(useCases.deactivate().deactivate(command(id, http))));
    }

    @PostMapping("/{id}/reactivate")
    @Operation(summary = "Bring a deactivated one back")
    public ResponseEntity<ApiEnvelope<PartyResponse>> reactivate(@PathVariable UUID id, HttpServletRequest http) {
        return Responses.ok(mapper.toResponse(useCases.reactivate().reactivate(command(id, http))));
    }

    private PartyCommand command(UUID partyId, HttpServletRequest http) {
        long userId = session.requireUserId();
        return new PartyCommand(userId, session.activeFirmId(http), type, partyId);
    }

    /** The use cases behind the endpoints, injected as one. */
    @Component
    record PartyUseCases(ListPartiesUseCase list, GetPartyUseCase get, CreatePartyUseCase create,
                         UpdatePartyUseCase update, DeactivatePartyUseCase deactivate,
                         ReactivatePartyUseCase reactivate) {
    }
}
