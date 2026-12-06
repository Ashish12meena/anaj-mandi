package com.mandi.api.v1.identity;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.identity.dto.request.SwitchFirmRequest;
import com.mandi.api.v1.identity.dto.response.ActiveFirmResponse;
import com.mandi.api.v1.identity.dto.response.MeResponse;
import com.mandi.api.v1.identity.mapper.IdentityApiMapper;
import com.mandi.application.port.in.GetCurrentUserUseCase;
import com.mandi.application.port.in.SwitchFirmUseCase;
import com.mandi.application.port.in.dto.ActiveFirmResult;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** The logged-in user and the active firm (PRD 4.4-4.5). */
@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "Me")
public class MeController {

    private final GetCurrentUserUseCase getCurrentUser;
    private final SwitchFirmUseCase switchFirm;
    private final SessionAuth session;
    private final IdentityApiMapper mapper;

    public MeController(GetCurrentUserUseCase getCurrentUser, SwitchFirmUseCase switchFirm, SessionAuth session,
                        IdentityApiMapper mapper) {
        this.getCurrentUser = getCurrentUser;
        this.switchFirm = switchFirm;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "The logged-in user, their firms and the active firm")
    public ResponseEntity<ApiEnvelope<MeResponse>> me(HttpServletRequest http) {
        return Responses.ok(mapper.toResponse(getCurrentUser.get(
                mapper.toQuery(session.requireUserId(), session.activeFirmId(http)))));
    }

    @PutMapping("/active-firm")
    @Operation(summary = "Switch to another firm the user is a member of")
    public ResponseEntity<ApiEnvelope<ActiveFirmResponse>> switchFirm(@Valid @RequestBody SwitchFirmRequest request,
                                                                      HttpServletRequest http) {
        ActiveFirmResult result = switchFirm.switchTo(mapper.toCommand(request, session.requireUserId()));
        session.setActiveFirm(http, result.firmId());
        return Responses.ok(mapper.toResponse(result));
    }
}
