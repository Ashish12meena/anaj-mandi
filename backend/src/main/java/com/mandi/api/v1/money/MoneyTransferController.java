package com.mandi.api.v1.money;

import java.net.URI;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.money.dto.request.CancelMoneyTransferRequest;
import com.mandi.api.v1.money.dto.request.RecordMoneyTransferRequest;
import com.mandi.api.v1.money.dto.response.MoneyTransferResponse;
import com.mandi.api.v1.money.mapper.MoneyMovementApiMapper;
import com.mandi.application.port.in.CancelMoneyTransferUseCase;
import com.mandi.application.port.in.GetMoneyTransferUseCase;
import com.mandi.application.port.in.RecordMoneyTransferUseCase;
import com.mandi.application.port.in.dto.MoneyTransferQuery;
import com.mandi.application.port.in.dto.MoneyTransferResult;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.common.web.Idempotent;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Money moved between the active firm's cash and bank accounts (PRD 13.3). Any member records and reads; owners cancel. */
@RestController
@RequestMapping(MoneyTransferController.PATH)
@Tag(name = "Transfers between cash and bank")
public class MoneyTransferController {

    static final String PATH = "/api/v1/money-transfers";

    private final RecordMoneyTransferUseCase record;
    private final CancelMoneyTransferUseCase cancel;
    private final GetMoneyTransferUseCase get;
    private final SessionAuth session;
    private final MoneyMovementApiMapper mapper;

    public MoneyTransferController(RecordMoneyTransferUseCase record, CancelMoneyTransferUseCase cancel, GetMoneyTransferUseCase get,
                                SessionAuth session, MoneyMovementApiMapper mapper) {
        this.record = record;
        this.cancel = cancel;
        this.get = get;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping("/{id}")
    @Operation(summary = "One transfer")
    public ResponseEntity<ApiEnvelope<MoneyTransferResponse>> get(@PathVariable UUID id, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(get.get(new MoneyTransferQuery(session.activeFirmId(http), userId, id))));
    }

    @PostMapping
    @Idempotent
    @Operation(summary = "Record money moved from one cash or bank account to another (PAY voucher)")
    public ResponseEntity<ApiEnvelope<MoneyTransferResponse>> record(@Valid @RequestBody RecordMoneyTransferRequest request,
                                                                  HttpServletRequest http) {
        long userId = session.requireUserId();
        MoneyTransferResult saved = record.record(mapper.toCommand(request, userId, session.activeFirmId(http)));
        return Responses.created(URI.create(PATH + "/" + saved.id()), mapper.toResponse(saved));
    }

    @PostMapping("/{id}/cancel")
    @Idempotent
    @Operation(summary = "Cancel a transfer with a reason (owner only)")
    public ResponseEntity<ApiEnvelope<MoneyTransferResponse>> cancel(@PathVariable UUID id,
                                                                  @Valid @RequestBody CancelMoneyTransferRequest request,
                                                                  HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(cancel.cancel(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }
}
