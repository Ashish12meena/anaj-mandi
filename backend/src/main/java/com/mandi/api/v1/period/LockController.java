package com.mandi.api.v1.period;

import jakarta.servlet.http.HttpServletRequest;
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
import com.mandi.api.v1.period.dto.request.CloseYearRequest;
import com.mandi.api.v1.period.dto.request.SetLockDateRequest;
import com.mandi.api.v1.period.dto.response.LockStatusResponse;
import com.mandi.api.v1.period.mapper.LockApiMapper;
import com.mandi.application.port.in.CloseYearUseCase;
import com.mandi.application.port.in.GetLockStatusUseCase;
import com.mandi.application.port.in.SetLockDateUseCase;
import com.mandi.application.port.in.dto.LockStatusQuery;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Lock date and financial year closing of the active firm (PRD 20.4). Any member reads; owners change. */
@RestController
@RequestMapping("/api/v1/lock")
@Tag(name = "Lock date")
public class LockController {

    private final GetLockStatusUseCase getStatus;
    private final SetLockDateUseCase setLockDate;
    private final CloseYearUseCase closeYear;
    private final SessionAuth session;
    private final LockApiMapper mapper;

    public LockController(GetLockStatusUseCase getStatus, SetLockDateUseCase setLockDate, CloseYearUseCase closeYear,
                          SessionAuth session, LockApiMapper mapper) {
        this.getStatus = getStatus;
        this.setLockDate = setLockDate;
        this.closeYear = closeYear;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "Lock date, financial years with their open items, and the lock history")
    public ResponseEntity<ApiEnvelope<LockStatusResponse>> get(HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(getStatus.get(new LockStatusQuery(userId, session.activeFirmId(http)))));
    }

    @PutMapping
    @Operation(summary = "Lock the books up to a date, or unlock (earlier date or none) with a reason (owner only)")
    public ResponseEntity<ApiEnvelope<LockStatusResponse>> set(@Valid @RequestBody SetLockDateRequest request,
                                                               HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(setLockDate.set(mapper.toCommand(request, userId, session.activeFirmId(http)))));
    }

    @PostMapping("/close-year")
    @Operation(summary = "Close an ended financial year: the books lock up to its last day (owner only)")
    public ResponseEntity<ApiEnvelope<LockStatusResponse>> closeYear(@Valid @RequestBody CloseYearRequest request,
                                                                     HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(closeYear.close(mapper.toCommand(request, userId, session.activeFirmId(http)))));
    }
}
