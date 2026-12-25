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
import com.mandi.api.v1.payment.dto.request.ApproveDeductionRequest;
import com.mandi.api.v1.payment.dto.request.CancelDeductionRequest;
import com.mandi.api.v1.payment.dto.request.RejectDeductionRequest;
import com.mandi.api.v1.payment.dto.request.RequestDeductionRequest;
import com.mandi.api.v1.payment.dto.response.DeductionListResponse;
import com.mandi.api.v1.payment.dto.response.DeductionResponse;
import com.mandi.api.v1.payment.mapper.DeductionApiMapper;
import com.mandi.application.port.in.ApproveDeductionUseCase;
import com.mandi.application.port.in.CancelDeductionUseCase;
import com.mandi.application.port.in.GetDeductionUseCase;
import com.mandi.application.port.in.ListDeductionsUseCase;
import com.mandi.application.port.in.RejectDeductionUseCase;
import com.mandi.application.port.in.RequestDeductionUseCase;
import com.mandi.application.port.in.dto.DeductionQuery;
import com.mandi.application.port.in.dto.DeductionResult;
import com.mandi.application.port.in.dto.DeductionsQuery;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.common.web.Idempotent;
import com.mandi.domain.enums.AdjustmentRequestStatus;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Additional farmer deductions of the active firm (PRD 12.4-12.6): any member requests one; the owner
 * approves (posting it), rejects, or cancels an approved one.
 */
@RestController
@RequestMapping(FarmerDeductionController.PATH)
@Tag(name = "Farmer deductions")
public class FarmerDeductionController {

    static final String PATH = "/api/v1/farmer-deductions";

    private final ListDeductionsUseCase list;
    private final GetDeductionUseCase get;
    private final RequestDeductionUseCase request;
    private final ApproveDeductionUseCase approve;
    private final RejectDeductionUseCase reject;
    private final CancelDeductionUseCase cancel;
    private final SessionAuth session;
    private final DeductionApiMapper mapper;

    public FarmerDeductionController(ListDeductionsUseCase list, GetDeductionUseCase get, RequestDeductionUseCase request,
                                     ApproveDeductionUseCase approve, RejectDeductionUseCase reject,
                                     CancelDeductionUseCase cancel, SessionAuth session, DeductionApiMapper mapper) {
        this.list = list;
        this.get = get;
        this.request = request;
        this.approve = approve;
        this.reject = reject;
        this.cancel = cancel;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "One page of deductions, newest first, filtered; export=true: every row that matches (at most 10,000), with the firm's pending count")
    public ResponseEntity<ApiEnvelope<DeductionListResponse>> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID farmerId, @RequestParam(required = false) UUID purchaseId,
            @RequestParam(required = false) AdjustmentRequestStatus status, @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
            @RequestParam(defaultValue = "false") boolean export,
            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new DeductionsQuery(session.activeFirmId(http), userId, from, to,
                farmerId, purchaseId, status, q, page, size, export))));
    }

    @GetMapping("/{id}")
    @Operation(summary = "One deduction")
    public ResponseEntity<ApiEnvelope<DeductionResponse>> get(@PathVariable UUID id, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(get.get(new DeductionQuery(session.activeFirmId(http), userId, id))));
    }

    @PostMapping
    @Idempotent
    @Operation(summary = "Request a deduction from a farmer; it waits for the owner's approval")
    public ResponseEntity<ApiEnvelope<DeductionResponse>> request(@Valid @RequestBody RequestDeductionRequest body,
                                                                  HttpServletRequest http) {
        long userId = session.requireUserId();
        DeductionResult saved = request.request(mapper.toCommand(body, userId, session.activeFirmId(http)));
        return Responses.created(URI.create(PATH + "/" + saved.id()), mapper.toResponse(saved));
    }

    @PostMapping("/{id}/approve")
    @Idempotent
    @Operation(summary = "Approve a pending deduction, posting it to the farmer's account")
    public ResponseEntity<ApiEnvelope<DeductionResponse>> approve(@PathVariable UUID id,
                                                                  @Valid @RequestBody(required = false) ApproveDeductionRequest body,
                                                                  HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(approve.approve(mapper.toCommand(body, userId, session.activeFirmId(http), id))));
    }

    @PostMapping("/{id}/reject")
    @Idempotent
    @Operation(summary = "Reject a pending deduction")
    public ResponseEntity<ApiEnvelope<DeductionResponse>> reject(@PathVariable UUID id,
                                                                 @Valid @RequestBody(required = false) RejectDeductionRequest body,
                                                                 HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(reject.reject(mapper.toCommand(body, userId, session.activeFirmId(http), id))));
    }

    @PostMapping("/{id}/cancel")
    @Idempotent
    @Operation(summary = "Cancel an approved deduction with a reason, reversing it")
    public ResponseEntity<ApiEnvelope<DeductionResponse>> cancel(@PathVariable UUID id,
                                                                 @Valid @RequestBody CancelDeductionRequest body,
                                                                 HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(cancel.cancel(mapper.toCommand(body, userId, session.activeFirmId(http), id))));
    }
}
