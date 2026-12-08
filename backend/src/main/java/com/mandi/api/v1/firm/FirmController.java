package com.mandi.api.v1.firm;

import java.net.URI;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.firm.dto.request.CreateFirmRequest;
import com.mandi.api.v1.firm.dto.response.FirmResponse;
import com.mandi.api.v1.firm.mapper.FirmApiMapper;
import com.mandi.application.port.in.CreateFirmUseCase;
import com.mandi.application.port.in.dto.FirmCreatedResult;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.common.web.Idempotent;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Firm registration (PRD 4.2). The logged-in user becomes the owner. */
@RestController
@RequestMapping("/api/v1/firms")
@Tag(name = "Firms")
public class FirmController {

    private static final Logger log = LoggerFactory.getLogger(FirmController.class);

    private final CreateFirmUseCase createFirm;
    private final SessionAuth session;
    private final FirmApiMapper mapper;

    public FirmController(CreateFirmUseCase createFirm, SessionAuth session, FirmApiMapper mapper) {
        this.createFirm = createFirm;
        this.session = session;
        this.mapper = mapper;
    }

    @PostMapping
    @Idempotent
    @Operation(summary = "Create a firm with its starting accounts, godown and mandi settings; it becomes the active firm")
    public ResponseEntity<ApiEnvelope<FirmResponse>> create(@Valid @RequestBody CreateFirmRequest request,
                                                            HttpServletRequest http) {
        FirmCreatedResult result = createFirm.create(mapper.toCommand(request, session.requireUserId()));
        session.setActiveFirm(http, result.firmId());
        log.info("Firm created firmId={}", result.id());
        return Responses.created(URI.create("/api/v1/firms/" + result.id()), mapper.toResponse(result));
    }
}
