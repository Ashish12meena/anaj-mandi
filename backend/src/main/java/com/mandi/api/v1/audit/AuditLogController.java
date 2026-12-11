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
import com.mandi.api.v1.audit.dto.response.AuditLogResponse;
import com.mandi.api.v1.audit.mapper.AuditLogApiMapper;
import com.mandi.application.port.in.ListAuditLogUseCase;
import com.mandi.application.port.in.dto.AuditLogQuery;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.AuditRecordType;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** The active firm's audit log (guideline 8.22, PRD 20.1): read-only, owner only. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Audit log")
public class AuditLogController {

    private final ListAuditLogUseCase list;
    private final SessionAuth session;
    private final AuditLogApiMapper mapper;

    public AuditLogController(ListAuditLogUseCase list, SessionAuth session, AuditLogApiMapper mapper) {
        this.list = list;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping("/audit-log")
    @Operation(summary = "One page of the firm's audit log, newest first, filtered by date, person, record type and action")
    public ResponseEntity<ApiEnvelope<AuditLogResponse>> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID memberId, @RequestParam(required = false) AuditRecordType type,
            @RequestParam(required = false) AuditAction action, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new AuditLogQuery(session.activeFirmId(http), userId, from, to,
                memberId, type, action, page, size))));
    }
}
