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
import com.mandi.api.v1.money.dto.request.CancelOwnerMoneyRequest;
import com.mandi.api.v1.money.dto.request.RecordOwnerMoneyRequest;
import com.mandi.api.v1.money.dto.response.OwnerMoneyResponse;
import com.mandi.api.v1.money.mapper.MoneyMovementApiMapper;
import com.mandi.application.port.in.CancelOwnerMoneyUseCase;
import com.mandi.application.port.in.GetOwnerMoneyUseCase;
import com.mandi.application.port.in.RecordOwnerMoneyUseCase;
import com.mandi.application.port.in.dto.OwnerMoneyQuery;
import com.mandi.application.port.in.dto.OwnerMoneyResult;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.common.web.Idempotent;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Money the owner adds to or withdraws from the active firm (PRD 13.3). Owners record and cancel; any member reads. */
@RestController
@RequestMapping(OwnerMoneyController.PATH)
@Tag(name = "Owner money")
public class OwnerMoneyController {

    static final String PATH = "/api/v1/owner-money";

    private final RecordOwnerMoneyUseCase record;
    private final CancelOwnerMoneyUseCase cancel;
    private final GetOwnerMoneyUseCase get;
    private final SessionAuth session;
    private final MoneyMovementApiMapper mapper;

    public OwnerMoneyController(RecordOwnerMoneyUseCase record, CancelOwnerMoneyUseCase cancel, GetOwnerMoneyUseCase get,
                                SessionAuth session, MoneyMovementApiMapper mapper) {
        this.record = record;
        this.cancel = cancel;
        this.get = get;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping("/{id}")
    @Operation(summary = "One owner money entry")
    public ResponseEntity<ApiEnvelope<OwnerMoneyResponse>> get(@PathVariable UUID id, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(get.get(new OwnerMoneyQuery(session.activeFirmId(http), userId, id))));
    }

    @PostMapping
    @Idempotent
    @Operation(summary = "Record money the owner adds (RCT voucher) or withdraws (PAY voucher); owner only")
    public ResponseEntity<ApiEnvelope<OwnerMoneyResponse>> record(@Valid @RequestBody RecordOwnerMoneyRequest request,
                                                                  HttpServletRequest http) {
        long userId = session.requireUserId();
        OwnerMoneyResult saved = record.record(mapper.toCommand(request, userId, session.activeFirmId(http)));
        return Responses.created(URI.create(PATH + "/" + saved.id()), mapper.toResponse(saved));
    }

    @PostMapping("/{id}/cancel")
    @Idempotent
    @Operation(summary = "Cancel an owner money entry with a reason (owner only)")
    public ResponseEntity<ApiEnvelope<OwnerMoneyResponse>> cancel(@PathVariable UUID id,
                                                                  @Valid @RequestBody CancelOwnerMoneyRequest request,
                                                                  HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(cancel.cancel(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }
}
