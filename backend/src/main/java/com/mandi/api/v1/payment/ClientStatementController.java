package com.mandi.api.v1.payment;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.payment.dto.response.ClientStatementResponse;
import com.mandi.api.v1.payment.mapper.ClientReceiptApiMapper;
import com.mandi.application.port.in.GetClientStatementUseCase;
import com.mandi.application.port.in.dto.ClientStatementQuery;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** A client's ledger (PRD 14.6): every entry that changed what they owe the firm. */
@RestController
@Tag(name = "Clients")
public class ClientStatementController {

    private final GetClientStatementUseCase statement;
    private final SessionAuth session;
    private final ClientReceiptApiMapper mapper;

    public ClientStatementController(GetClientStatementUseCase statement, SessionAuth session, ClientReceiptApiMapper mapper) {
        this.statement = statement;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping("/api/v1/clients/{id}/statement")
    @Operation(summary = "The client's ledger, oldest first, with their balance")
    public ResponseEntity<ApiEnvelope<ClientStatementResponse>> statement(@PathVariable UUID id, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(statement.get(new ClientStatementQuery(session.activeFirmId(http), userId, id))));
    }
}
