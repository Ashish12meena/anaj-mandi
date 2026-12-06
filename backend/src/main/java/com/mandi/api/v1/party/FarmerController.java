package com.mandi.api.v1.party;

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
import io.swagger.v3.oas.annotations.tags.Tag;

/** Farmers of the active firm (PRD 7.1, 7.5). Owner and staff alike list, add, edit and deactivate them. */
@RestController
@RequestMapping("/api/v1/farmers")
@Tag(name = "Farmers")
public class FarmerController {

    private static final PartyType TYPE = PartyType.FARMER;

    private final ListPartiesUseCase list;
    private final GetPartyUseCase get;
    private final CreatePartyUseCase create;
    private final UpdatePartyUseCase update;
    private final DeactivatePartyUseCase deactivate;
    private final ReactivatePartyUseCase reactivate;
    private final SessionAuth session;
    private final PartyApiMapper mapper;

    public FarmerController(ListPartiesUseCase list, GetPartyUseCase get, CreatePartyUseCase create,
                            UpdatePartyUseCase update, DeactivatePartyUseCase deactivate,
                            ReactivatePartyUseCase reactivate, SessionAuth session, PartyApiMapper mapper) {
        this.list = list;
        this.get = get;
        this.create = create;
        this.update = update;
        this.deactivate = deactivate;
        this.reactivate = reactivate;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "Every farmer, active or not, by name, with balance (firm owes them; negative = advance)")
    public ResponseEntity<ApiEnvelope<PartyListResponse>> list(HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new PartiesQuery(userId, session.activeFirmId(http), TYPE))));
    }

    @GetMapping("/{id}")
    @Operation(summary = "One farmer with balance and last activity")
    public ResponseEntity<ApiEnvelope<PartyResponse>> get(@PathVariable UUID id, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(get.get(new PartyQuery(userId, session.activeFirmId(http), TYPE, id))));
    }

    @PostMapping
    @Operation(summary = "Add a farmer; only the name is required, a mobile number another record uses is allowed")
    public ResponseEntity<ApiEnvelope<PartyResponse>> create(@Valid @RequestBody PartyRequest request,
                                                             HttpServletRequest http) {
        long userId = session.requireUserId();
        PartyResult created = create.create(mapper.toCreate(request, userId, session.activeFirmId(http), TYPE));
        return Responses.created(URI.create("/api/v1/farmers/" + created.id()), mapper.toResponse(created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change a farmer's details")
    public ResponseEntity<ApiEnvelope<PartyResponse>> update(@PathVariable UUID id,
                                                             @Valid @RequestBody PartyRequest request,
                                                             HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(update.update(mapper.toUpdate(request, userId, session.activeFirmId(http), TYPE, id))));
    }

    @PostMapping("/{id}/deactivate")
    @Operation(summary = "Hide a farmer from selection lists, keeping the history; not while a balance is open")
    public ResponseEntity<ApiEnvelope<PartyResponse>> deactivate(@PathVariable UUID id, HttpServletRequest http) {
        return Responses.ok(mapper.toResponse(deactivate.deactivate(command(id, http))));
    }

    @PostMapping("/{id}/reactivate")
    @Operation(summary = "Bring a deactivated farmer back")
    public ResponseEntity<ApiEnvelope<PartyResponse>> reactivate(@PathVariable UUID id, HttpServletRequest http) {
        return Responses.ok(mapper.toResponse(reactivate.reactivate(command(id, http))));
    }

    private PartyCommand command(UUID partyId, HttpServletRequest http) {
        long userId = session.requireUserId();
        return new PartyCommand(userId, session.activeFirmId(http), TYPE, partyId);
    }
}
