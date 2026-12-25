package com.mandi.api.v1.audit;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.audit.dto.response.ActivityResponse;
import com.mandi.api.v1.audit.dto.response.AuditLogResponse;
import com.mandi.api.v1.audit.mapper.AuditLogApiMapper;
import com.mandi.application.port.in.GetActivityUseCase;
import com.mandi.application.port.in.ListAuditLogUseCase;
import com.mandi.application.port.in.dto.ActivityQuery;
import com.mandi.application.port.in.dto.AuditLogQuery;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.AuditActivity;
import com.mandi.domain.enums.AuditRecordType;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** The active firm's audit log (guideline 8.22, PRD 20.1), as entries and counted per person: read-only. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Audit log")
public class AuditLogController {

    private final ListAuditLogUseCase list;
    private final GetActivityUseCase activity;
    private final SessionAuth session;
    private final AuditLogApiMapper mapper;

    public AuditLogController(ListAuditLogUseCase list, GetActivityUseCase activity, SessionAuth session, AuditLogApiMapper mapper) {
        this.list = list;
        this.activity = activity;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping("/audit-log")
    @Operation(summary = "One page of the firm's audit log, newest first, filtered by date, person, record type, action and activity")
    public ResponseEntity<ApiEnvelope<AuditLogResponse>> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID memberId, @RequestParam(required = false) AuditRecordType type,
            @RequestParam(required = false) AuditAction action, @RequestParam(required = false) AuditActivity activity,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new AuditLogQuery(session.activeFirmId(http), userId, from, to,
                memberId, type, action, activity, page, size))));
    }

    @GetMapping("/activity")
    @Operation(summary = "What each person of the firm did from one date to another (default today), counted from the audit log")
    public ResponseEntity<ApiEnvelope<ActivityResponse>> activity(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(activity.activity(new ActivityQuery(session.activeFirmId(http), userId, from, to))));
    }
}
