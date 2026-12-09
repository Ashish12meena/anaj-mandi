package com.mandi.api.v1.sales;

import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.sales.dto.request.CancelSaleRequest;
import com.mandi.api.v1.sales.dto.request.ConfirmSaleRequest;
import com.mandi.api.v1.sales.dto.request.PrintSaleRequest;
import com.mandi.api.v1.sales.dto.request.SaleDetailsRequest;
import com.mandi.api.v1.sales.dto.request.SaveSaleRequest;
import com.mandi.api.v1.sales.dto.response.SaleListResponse;
import com.mandi.api.v1.sales.dto.response.SaleResponse;
import com.mandi.api.v1.sales.dto.response.SaleSettingsResponse;
import com.mandi.api.v1.sales.mapper.SaleApiMapper;
import com.mandi.application.port.in.CancelSaleUseCase;
import com.mandi.application.port.in.ConfirmSaleUseCase;
import com.mandi.application.port.in.CreateSaleDraftUseCase;
import com.mandi.application.port.in.DeleteSaleDraftUseCase;
import com.mandi.application.port.in.GetSaleSettingsUseCase;
import com.mandi.application.port.in.GetSaleUseCase;
import com.mandi.application.port.in.ListSalesUseCase;
import com.mandi.application.port.in.RecordSalePrintUseCase;
import com.mandi.application.port.in.UpdateSaleDetailsUseCase;
import com.mandi.application.port.in.UpdateSaleDraftUseCase;
import com.mandi.application.port.in.dto.SaleQuery;
import com.mandi.application.port.in.dto.SaleRefCommand;
import com.mandi.application.port.in.dto.SaleResult;
import com.mandi.application.port.in.dto.SaleSettingsQuery;
import com.mandi.application.port.in.dto.SalesQuery;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.common.web.Idempotent;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Sales of the active firm (PRD 14, 19.4, 20). Any member drafts, confirms, edits record-only
 * details and prints; a draft is changed or deleted by its creator or an owner; only an owner cancels.
 */
@RestController
@RequestMapping(SaleController.PATH)
@Tag(name = "Sales")
public class SaleController {

    static final String PATH = "/api/v1/sales";

    private final GetSaleSettingsUseCase settings;
    private final ListSalesUseCase list;
    private final GetSaleUseCase get;
    private final CreateSaleDraftUseCase create;
    private final UpdateSaleDraftUseCase update;
    private final DeleteSaleDraftUseCase delete;
    private final ConfirmSaleUseCase confirm;
    private final CancelSaleUseCase cancel;
    private final UpdateSaleDetailsUseCase details;
    private final RecordSalePrintUseCase print;
    private final SessionAuth session;
    private final SaleApiMapper mapper;

    public SaleController(GetSaleSettingsUseCase settings, ListSalesUseCase list, GetSaleUseCase get,
                          CreateSaleDraftUseCase create, UpdateSaleDraftUseCase update, DeleteSaleDraftUseCase delete,
                          ConfirmSaleUseCase confirm, CancelSaleUseCase cancel, UpdateSaleDetailsUseCase details,
                          RecordSalePrintUseCase print, SessionAuth session, SaleApiMapper mapper) {
        this.settings = settings;
        this.list = list;
        this.get = get;
        this.create = create;
        this.update = update;
        this.delete = delete;
        this.confirm = confirm;
        this.cancel = cancel;
        this.details = details;
        this.print = print;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping("/settings")
    @Operation(summary = "The sale charges of a mandi on a date (default today) and the stock of a godown + crop")
    public ResponseEntity<ApiEnvelope<SaleSettingsResponse>> settings(
            @RequestParam(required = false) UUID mandiId, @RequestParam(required = false) UUID cropId,
            @RequestParam(required = false) UUID godownId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(settings.get(
                new SaleSettingsQuery(session.activeFirmId(http), userId, mandiId, cropId, godownId, date))));
    }

    @GetMapping
    @Operation(summary = "One page of the sale register, newest first, filtered")
    public ResponseEntity<ApiEnvelope<SaleListResponse>> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID cropId, @RequestParam(required = false) UUID godownId,
            @RequestParam(required = false) UUID clientId, @RequestParam(required = false) String q,
            @RequestParam(required = false) DocumentStatus status,
            @RequestParam(required = false) PaymentStatus paymentStatus,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new SalesQuery(session.activeFirmId(http), userId, from, to,
                cropId, godownId, clientId, q, status, paymentStatus, page, size))));
    }

    @GetMapping("/{id}")
    @Operation(summary = "One sale with its lines, costing, receipts and linked expenses")
    public ResponseEntity<ApiEnvelope<SaleResponse>> get(@PathVariable UUID id, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(get.get(new SaleQuery(session.activeFirmId(http), userId, id))));
    }

    @PostMapping
    @Idempotent
    @Operation(summary = "Save a new sale as a draft (no number, no balance, no stock)")
    public ResponseEntity<ApiEnvelope<SaleResponse>> create(@Valid @RequestBody SaveSaleRequest request,
                                                            HttpServletRequest http) {
        long userId = session.requireUserId();
        SaleResult created = create.create(mapper.toCommand(request, userId, session.activeFirmId(http), null));
        return Responses.created(URI.create(PATH + "/" + created.id()), mapper.toResponse(created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change a draft (its creator or an owner)")
    public ResponseEntity<ApiEnvelope<SaleResponse>> update(@PathVariable UUID id,
                                                            @Valid @RequestBody SaveSaleRequest request,
                                                            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(update.update(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a draft (its creator or an owner)")
    public ResponseEntity<Void> delete(@PathVariable UUID id, HttpServletRequest http) {
        long userId = session.requireUserId();
        delete.delete(new SaleRefCommand(session.activeFirmId(http), userId, id));
        return Responses.noContent();
    }

    @PostMapping("/{id}/confirm")
    @Idempotent
    @Operation(summary = "Confirm a saved draft: stock check, number, books, stock out, linked expenses, client advances")
    public ResponseEntity<ApiEnvelope<SaleResponse>> confirm(@PathVariable UUID id,
                                                             @Valid @RequestBody ConfirmSaleRequest request,
                                                             HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(confirm.confirm(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }

    @PostMapping("/{id}/cancel")
    @Idempotent
    @Operation(summary = "Cancel a confirmed sale with a reason, reversing everything it did (owner only)")
    public ResponseEntity<ApiEnvelope<SaleResponse>> cancel(@PathVariable UUID id,
                                                            @Valid @RequestBody CancelSaleRequest request,
                                                            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(cancel.cancel(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }

    @PutMapping("/{id}/details")
    @Operation(summary = "Change the record-only details of a confirmed sale (never an amount)")
    public ResponseEntity<ApiEnvelope<SaleResponse>> details(@PathVariable UUID id,
                                                             @Valid @RequestBody SaleDetailsRequest request,
                                                             HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(details.update(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }

    @PostMapping("/{id}/print")
    @Operation(summary = "Log a print or reprint of the sale bill")
    public ResponseEntity<Void> print(@PathVariable UUID id, @RequestBody(required = false) PrintSaleRequest request,
                                      HttpServletRequest http) {
        long userId = session.requireUserId();
        print.printed(mapper.toCommand(request, userId, session.activeFirmId(http), id));
        return Responses.noContent();
    }
}
