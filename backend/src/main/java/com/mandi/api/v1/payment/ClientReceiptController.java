package com.mandi.api.v1.payment;

import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.payment.dto.request.CancelClientReceiptRequest;
import com.mandi.api.v1.payment.dto.request.RecordClientReceiptRequest;
import com.mandi.api.v1.payment.dto.response.ClientOpenBillsResponse;
import com.mandi.api.v1.payment.dto.response.ClientReceiptListResponse;
import com.mandi.api.v1.payment.dto.response.ClientReceiptResponse;
import com.mandi.api.v1.payment.mapper.ClientReceiptApiMapper;
import com.mandi.application.port.in.CancelClientReceiptUseCase;
import com.mandi.application.port.in.GetClientReceiptUseCase;
import com.mandi.application.port.in.ListClientOpenBillsUseCase;
import com.mandi.application.port.in.ListClientReceiptsUseCase;
import com.mandi.application.port.in.RecordClientReceiptUseCase;
import com.mandi.application.port.in.dto.ClientOpenBillsQuery;
import com.mandi.application.port.in.dto.ClientReceiptQuery;
import com.mandi.application.port.in.dto.ClientReceiptResult;
import com.mandi.application.port.in.dto.ClientReceiptsQuery;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.common.web.Idempotent;
import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.RecordStatus;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Money received from clients of the active firm (PRD 14.6, 19.2, 20.3). Each action needs its permission.
 */
@RestController
@RequestMapping(ClientReceiptController.PATH)
@Tag(name = "Client receipts")
public class ClientReceiptController {

    static final String PATH = "/api/v1/client-receipts";

    private final ListClientReceiptsUseCase list;
    private final GetClientReceiptUseCase get;
    private final ListClientOpenBillsUseCase openBills;
    private final RecordClientReceiptUseCase record;
    private final CancelClientReceiptUseCase cancel;
    private final SessionAuth session;
    private final ClientReceiptApiMapper mapper;

    public ClientReceiptController(ListClientReceiptsUseCase list, GetClientReceiptUseCase get,
                                   ListClientOpenBillsUseCase openBills, RecordClientReceiptUseCase record,
                                   CancelClientReceiptUseCase cancel, SessionAuth session, ClientReceiptApiMapper mapper) {
        this.list = list;
        this.get = get;
        this.openBills = openBills;
        this.record = record;
        this.cancel = cancel;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "One page of the client receipt register, newest first, filtered; export=true: every row that matches (at most 10,000)")
    public ResponseEntity<ApiEnvelope<ClientReceiptListResponse>> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID clientId, @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID accountId, @RequestParam(required = false) PaymentMode mode,
            @RequestParam(required = false) RecordStatus status,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
            @RequestParam(defaultValue = "false") boolean export,
            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new ClientReceiptsQuery(session.activeFirmId(http), userId, from,
                to, clientId, q, accountId, mode, status, page, size, export))));
    }

    @GetMapping("/open-bills")
    @Operation(summary = "Bills clients (or one client) still owe, oldest first: what a receipt can settle")
    public ResponseEntity<ApiEnvelope<ClientOpenBillsResponse>> openBills(@RequestParam(required = false) UUID clientId,
                                                                          HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(openBills.list(new ClientOpenBillsQuery(session.activeFirmId(http), userId,
                clientId))));
    }

    @GetMapping("/{id}")
    @Operation(summary = "One client receipt with the bills it settled")
    public ResponseEntity<ApiEnvelope<ClientReceiptResponse>> get(@PathVariable UUID id, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(get.get(new ClientReceiptQuery(session.activeFirmId(http), userId, id))));
    }

    @PostMapping
    @Idempotent
    @Operation(summary = "Record money received from a client: voucher number, books, and the bills it settles")
    public ResponseEntity<ApiEnvelope<ClientReceiptResponse>> record(@Valid @RequestBody RecordClientReceiptRequest request,
                                                                     HttpServletRequest http) {
        long userId = session.requireUserId();
        ClientReceiptResult saved = record.record(mapper.toCommand(request, userId, session.activeFirmId(http)));
        return Responses.created(URI.create(PATH + "/" + saved.id()), mapper.toResponse(saved));
    }

    @PostMapping("/{id}/cancel")
    @Idempotent
    @Operation(summary = "Cancel a client receipt with a reason: the client owes it again")
    public ResponseEntity<ApiEnvelope<ClientReceiptResponse>> cancel(@PathVariable UUID id,
                                                                     @Valid @RequestBody CancelClientReceiptRequest request,
                                                                     HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(cancel.cancel(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }
}
