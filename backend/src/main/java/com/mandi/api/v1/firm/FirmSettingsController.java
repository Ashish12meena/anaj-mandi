package com.mandi.api.v1.firm;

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
import com.mandi.api.v1.firm.dto.request.UpdateFirmPreferencesRequest;
import com.mandi.api.v1.firm.dto.request.UpdateFirmProfileRequest;
import com.mandi.api.v1.firm.dto.response.FirmSettingsResponse;
import com.mandi.api.v1.firm.mapper.FirmSettingsApiMapper;
import com.mandi.application.port.in.GetFirmSettingsUseCase;
import com.mandi.application.port.in.UpdateFirmPreferencesUseCase;
import com.mandi.application.port.in.UpdateFirmProfileUseCase;
import com.mandi.application.port.in.dto.FirmSettingsQuery;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Settings of the active firm (PRD 4.3). Any member can read them; only an owner can change them. */
@RestController
@RequestMapping("/api/v1/firm-settings")
@Tag(name = "Firm settings")
public class FirmSettingsController {

    private final GetFirmSettingsUseCase getSettings;
    private final UpdateFirmProfileUseCase updateProfile;
    private final UpdateFirmPreferencesUseCase updatePreferences;
    private final SessionAuth session;
    private final FirmSettingsApiMapper mapper;

    public FirmSettingsController(GetFirmSettingsUseCase getSettings, UpdateFirmProfileUseCase updateProfile,
                                  UpdateFirmPreferencesUseCase updatePreferences, SessionAuth session,
                                  FirmSettingsApiMapper mapper) {
        this.getSettings = getSettings;
        this.updateProfile = updateProfile;
        this.updatePreferences = updatePreferences;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "Profile, preferences, godown and mandi choices and next document numbers of the active firm")
    public ResponseEntity<ApiEnvelope<FirmSettingsResponse>> get(HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(getSettings.get(new FirmSettingsQuery(userId, session.activeFirmId(http)))));
    }

    @PutMapping("/profile")
    @Operation(summary = "Change the firm's name, contact and address (owner only)")
    public ResponseEntity<ApiEnvelope<FirmSettingsResponse>> updateProfile(
            @Valid @RequestBody UpdateFirmProfileRequest request, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(
                updateProfile.update(mapper.toCommand(request, userId, session.activeFirmId(http)))));
    }

    @PutMapping("/preferences")
    @Operation(summary = "Change stock receipt mode, bill language, default godown and default mandi (owner only)")
    public ResponseEntity<ApiEnvelope<FirmSettingsResponse>> updatePreferences(
            @Valid @RequestBody UpdateFirmPreferencesRequest request, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(
                updatePreferences.update(mapper.toCommand(request, userId, session.activeFirmId(http)))));
    }
}
