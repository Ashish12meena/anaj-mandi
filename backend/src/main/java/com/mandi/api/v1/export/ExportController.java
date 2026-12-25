package com.mandi.api.v1.export;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.v1.export.dto.request.RecordExportRequest;
import com.mandi.api.support.response.Responses;
import com.mandi.application.port.in.RecordExportUseCase;
import com.mandi.application.port.in.dto.RecordExportCommand;
import com.mandi.api.support.session.SessionAuth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

/** Files of registers, reports and statements are made in the browser; the server records that they were (PRD 19.7). */
@RestController
@RequestMapping("/api/v1/exports")
@Tag(name = "Exports")
public class ExportController {

    private final RecordExportUseCase record;
    private final SessionAuth session;

    public ExportController(RecordExportUseCase record, SessionAuth session) {
        this.record = record;
        this.session = session;
    }

    @PostMapping
    @Operation(summary = "Record in the audit log that a register, report or statement is exported (before the file is made)")
    public ResponseEntity<Void> record(@RequestBody RecordExportRequest r, HttpServletRequest http) {
        long userId = session.requireUserId();
        record.record(new RecordExportCommand(session.activeFirmId(http), userId, r.report(), r.format(), r.name(), r.from(),
                r.to(), r.rows()));
        return Responses.noContent();
    }
}
