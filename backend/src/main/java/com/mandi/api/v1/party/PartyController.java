package com.mandi.api.v1.party;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.party.dto.response.SameMobileResponse;
import com.mandi.api.v1.party.mapper.PartyApiMapper;
import com.mandi.application.port.in.FindSameMobileUseCase;
import com.mandi.application.port.in.dto.SameMobileQuery;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Questions about farmers and clients together (PRD 7.3). */
@RestController
@RequestMapping("/api/v1/parties")
@Tag(name = "Farmers and clients")
public class PartyController {

    private final FindSameMobileUseCase sameMobile;
    private final SessionAuth session;
    private final PartyApiMapper mapper;

    public PartyController(FindSameMobileUseCase sameMobile, SessionAuth session, PartyApiMapper mapper) {
        this.sameMobile = sameMobile;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping("/same-mobile")
    @Operation(summary = "Farmers and clients already using this mobile number, for the warning before saving (PRD 7.3)")
    public ResponseEntity<ApiEnvelope<SameMobileResponse>> sameMobile(@RequestParam String mobile,
                                                                      @RequestParam(required = false) UUID except,
                                                                      HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(sameMobile.find(new SameMobileQuery(userId, session.activeFirmId(http), mobile, except))));
    }
}
