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
import com.mandi.api.v1.payment.dto.request.CancelFarmerPaymentRequest;
import com.mandi.api.v1.payment.dto.request.RecordFarmerPaymentRequest;
import com.mandi.api.v1.payment.dto.response.FarmerOpenBillsResponse;
import com.mandi.api.v1.payment.dto.response.FarmerPaymentListResponse;
import com.mandi.api.v1.payment.dto.response.FarmerPaymentResponse;
import com.mandi.api.v1.payment.mapper.FarmerPaymentApiMapper;
import com.mandi.application.port.in.CancelFarmerPaymentUseCase;
import com.mandi.application.port.in.GetFarmerPaymentUseCase;
import com.mandi.application.port.in.ListFarmerOpenBillsUseCase;
import com.mandi.application.port.in.ListFarmerPaymentsUseCase;
import com.mandi.application.port.in.RecordFarmerPaymentUseCase;
import com.mandi.application.port.in.dto.FarmerOpenBillsQuery;
import com.mandi.application.port.in.dto.FarmerPaymentQuery;
import com.mandi.application.port.in.dto.FarmerPaymentResult;
import com.mandi.application.port.in.dto.FarmerPaymentsQuery;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.common.web.Idempotent;
import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.RecordStatus;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Payments to farmers of the active firm (PRD 12.2-12.3, 19.2, 20.3). Each action needs its permission.
 */
@RestController
@RequestMapping(FarmerPaymentController.PATH)
@Tag(name = "Farmer payments")
public class FarmerPaymentController {

    static final String PATH = "/api/v1/farmer-payments";

    private final ListFarmerPaymentsUseCase list;
    private final GetFarmerPaymentUseCase get;
    private final ListFarmerOpenBillsUseCase openBills;
    private final RecordFarmerPaymentUseCase record;
    private final CancelFarmerPaymentUseCase cancel;
    private final SessionAuth session;
    private final FarmerPaymentApiMapper mapper;

    public FarmerPaymentController(ListFarmerPaymentsUseCase list, GetFarmerPaymentUseCase get,
                                   ListFarmerOpenBillsUseCase openBills, RecordFarmerPaymentUseCase record,
                                   CancelFarmerPaymentUseCase cancel, SessionAuth session, FarmerPaymentApiMapper mapper) {
        this.list = list;
        this.get = get;
        this.openBills = openBills;
        this.record = record;
        this.cancel = cancel;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "One page of the farmer payment register, newest first, filtered; export=true: every row that matches (at most 10,000)")
    public ResponseEntity<ApiEnvelope<FarmerPaymentListResponse>> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID farmerId, @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID accountId, @RequestParam(required = false) PaymentMode mode,
            @RequestParam(required = false) RecordStatus status,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
            @RequestParam(defaultValue = "false") boolean export,
            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new FarmerPaymentsQuery(session.activeFirmId(http), userId, from,
                to, farmerId, q, accountId, mode, status, page, size, export))));
    }

    @GetMapping("/open-bills")
    @Operation(summary = "Bills still owed to farmers (or one farmer), oldest first: what a payment can settle")
    public ResponseEntity<ApiEnvelope<FarmerOpenBillsResponse>> openBills(@RequestParam(required = false) UUID farmerId,
                                                                          HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(openBills.list(new FarmerOpenBillsQuery(session.activeFirmId(http), userId,
                farmerId))));
    }

    @GetMapping("/{id}")
    @Operation(summary = "One farmer payment with the bills it settled")
    public ResponseEntity<ApiEnvelope<FarmerPaymentResponse>> get(@PathVariable UUID id, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(get.get(new FarmerPaymentQuery(session.activeFirmId(http), userId, id))));
    }

    @PostMapping
    @Idempotent
    @Operation(summary = "Record a payment to a farmer: voucher number, books, and the bills it settles")
    public ResponseEntity<ApiEnvelope<FarmerPaymentResponse>> record(@Valid @RequestBody RecordFarmerPaymentRequest request,
                                                                     HttpServletRequest http) {
        long userId = session.requireUserId();
        FarmerPaymentResult saved = record.record(mapper.toCommand(request, userId, session.activeFirmId(http)));
        return Responses.created(URI.create(PATH + "/" + saved.id()), mapper.toResponse(saved));
    }

    @PostMapping("/{id}/cancel")
    @Idempotent
    @Operation(summary = "Cancel a farmer payment with a reason: the farmer is owed it again")
    public ResponseEntity<ApiEnvelope<FarmerPaymentResponse>> cancel(@PathVariable UUID id,
                                                                     @Valid @RequestBody CancelFarmerPaymentRequest request,
                                                                     HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(cancel.cancel(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }
}
