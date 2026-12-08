package com.mandi.api.v1.payment;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.payment.dto.response.FarmerStatementResponse;
import com.mandi.api.v1.payment.mapper.FarmerPaymentApiMapper;
import com.mandi.application.port.in.GetFarmerStatementUseCase;
import com.mandi.application.port.in.dto.FarmerStatementQuery;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** A farmer's ledger (PRD 10.2): every entry that changed what the firm owes them. */
@RestController
@Tag(name = "Farmers")
public class FarmerStatementController {

    private final GetFarmerStatementUseCase statement;
    private final SessionAuth session;
    private final FarmerPaymentApiMapper mapper;

    public FarmerStatementController(GetFarmerStatementUseCase statement, SessionAuth session, FarmerPaymentApiMapper mapper) {
        this.statement = statement;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping("/api/v1/farmers/{id}/statement")
    @Operation(summary = "The farmer's ledger, oldest first, with their balance")
    public ResponseEntity<ApiEnvelope<FarmerStatementResponse>> statement(@PathVariable UUID id, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(statement.get(new FarmerStatementQuery(session.activeFirmId(http), userId, id))));
    }
}
