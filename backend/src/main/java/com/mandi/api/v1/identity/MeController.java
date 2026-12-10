package com.mandi.api.v1.identity;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.identity.dto.request.ChangePasswordRequest;
import com.mandi.api.v1.identity.dto.request.ConfirmMobileChangeRequest;
import com.mandi.api.v1.identity.dto.request.StartMobileChangeRequest;
import com.mandi.api.v1.identity.dto.request.SwitchFirmRequest;
import com.mandi.api.v1.identity.dto.request.UpdateProfileRequest;
import com.mandi.api.v1.identity.dto.response.ActiveFirmResponse;
import com.mandi.api.v1.identity.dto.response.MeResponse;
import com.mandi.api.v1.identity.dto.response.OtpSentResponse;
import com.mandi.api.v1.identity.mapper.IdentityApiMapper;
import com.mandi.application.port.in.ChangeMyPasswordUseCase;
import com.mandi.application.port.in.ConfirmMobileChangeUseCase;
import com.mandi.application.port.in.GetCurrentUserUseCase;
import com.mandi.application.port.in.StartMobileChangeUseCase;
import com.mandi.application.port.in.SwitchFirmUseCase;
import com.mandi.application.port.in.UpdateMyProfileUseCase;
import com.mandi.application.port.in.dto.ActiveFirmResult;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** The logged-in user and the active firm (PRD 4.4-4.5), and My account (docs/plan.md). */
@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "Me")
public class MeController {

    private final GetCurrentUserUseCase getCurrentUser;
    private final SwitchFirmUseCase switchFirm;
    private final UpdateMyProfileUseCase updateProfile;
    private final ChangeMyPasswordUseCase changePassword;
    private final StartMobileChangeUseCase startMobileChange;
    private final ConfirmMobileChangeUseCase confirmMobileChange;
    private final SessionAuth session;
    private final IdentityApiMapper mapper;

    public MeController(GetCurrentUserUseCase getCurrentUser, SwitchFirmUseCase switchFirm, UpdateMyProfileUseCase updateProfile,
                        ChangeMyPasswordUseCase changePassword, StartMobileChangeUseCase startMobileChange,
                        ConfirmMobileChangeUseCase confirmMobileChange, SessionAuth session, IdentityApiMapper mapper) {
        this.getCurrentUser = getCurrentUser;
        this.switchFirm = switchFirm;
        this.updateProfile = updateProfile;
        this.changePassword = changePassword;
        this.startMobileChange = startMobileChange;
        this.confirmMobileChange = confirmMobileChange;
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

    @PutMapping("/profile")
    @Operation(summary = "My account: change my name and contact details")
    public ResponseEntity<ApiEnvelope<MeResponse>> profile(@Valid @RequestBody UpdateProfileRequest request, HttpServletRequest http) {
        return Responses.ok(mapper.toResponse(updateProfile.updateProfile(
                mapper.toCommand(request, session.requireUserId(), session.activeFirmId(http)))));
    }

    @PutMapping("/password")
    @Operation(summary = "My account: a new password, given the current one (WRONG_PASSWORD); my other sessions end")
    public ResponseEntity<Void> password(@Valid @RequestBody ChangePasswordRequest request, HttpServletRequest http) {
        HttpSession current = http.getSession(false);
        changePassword.changePassword(mapper.toCommand(request, session.requireUserId(), current == null ? null : current.getId()));
        return Responses.noContent();
    }

    @PostMapping("/mobile")
    @Operation(summary = "My account: send a code to a new mobile number, given my password (MOBILE_IN_USE, SAME_MOBILE)")
    public ResponseEntity<ApiEnvelope<OtpSentResponse>> startMobileChange(@Valid @RequestBody StartMobileChangeRequest request) {
        return Responses.ok(mapper.toResponse(startMobileChange.startMobileChange(mapper.toCommand(request, session.requireUserId()))));
    }

    @PostMapping("/mobile/verify")
    @Operation(summary = "My account: the code from the new number makes it my sign-in number")
    public ResponseEntity<ApiEnvelope<MeResponse>> confirmMobileChange(@Valid @RequestBody ConfirmMobileChangeRequest request,
                                                                       HttpServletRequest http) {
        return Responses.ok(mapper.toResponse(confirmMobileChange.confirmMobileChange(
                mapper.toCommand(request, session.requireUserId(), session.activeFirmId(http)))));
    }
}
