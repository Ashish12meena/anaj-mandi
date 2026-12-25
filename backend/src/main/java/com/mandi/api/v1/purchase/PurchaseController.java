package com.mandi.api.v1.purchase;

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
import com.mandi.api.v1.purchase.dto.request.CancelPurchaseRequest;
import com.mandi.api.v1.purchase.dto.request.ReceiveStockRequest;
import com.mandi.api.v1.purchase.dto.request.ConfirmPurchaseRequest;
import com.mandi.api.v1.purchase.dto.request.PrintPurchaseRequest;
import com.mandi.api.v1.purchase.dto.request.PurchaseDetailsRequest;
import com.mandi.api.v1.purchase.dto.request.SavePurchaseRequest;
import com.mandi.api.v1.purchase.dto.response.PurchaseListResponse;
import com.mandi.api.v1.purchase.dto.response.PurchaseResponse;
import com.mandi.api.v1.purchase.dto.response.PurchaseSettingsResponse;
import com.mandi.api.v1.purchase.dto.response.SameParchiResponse;
import com.mandi.api.v1.purchase.mapper.PurchaseApiMapper;
import com.mandi.application.port.in.CancelPurchaseUseCase;
import com.mandi.application.port.in.CancelStockReceiptUseCase;
import com.mandi.application.port.in.ReceivePurchaseStockUseCase;
import com.mandi.application.port.in.FindSameParchiUseCase;
import com.mandi.application.port.in.GetPurchaseSettingsBundleUseCase;
import com.mandi.application.port.in.dto.PurchaseSettingsBundleQuery;
import com.mandi.api.v1.purchase.dto.response.PurchaseSettingsBundleResponse;
import com.mandi.application.port.in.ConfirmPurchaseUseCase;
import com.mandi.application.port.in.CreatePurchaseDraftUseCase;
import com.mandi.application.port.in.DeletePurchaseDraftUseCase;
import com.mandi.application.port.in.GetPurchaseSettingsUseCase;
import com.mandi.application.port.in.GetPurchaseUseCase;
import com.mandi.application.port.in.ListPurchasesUseCase;
import com.mandi.application.port.in.RecordPurchasePrintUseCase;
import com.mandi.application.port.in.UpdatePurchaseDetailsUseCase;
import com.mandi.application.port.in.UpdatePurchaseDraftUseCase;
import com.mandi.application.port.in.dto.PurchaseQuery;
import com.mandi.application.port.in.dto.PurchaseRefCommand;
import com.mandi.application.port.in.dto.PurchaseResult;
import com.mandi.application.port.in.dto.PurchaseSettingsQuery;
import com.mandi.application.port.in.dto.PurchasesQuery;
import com.mandi.application.port.in.dto.SameParchiQuery;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.domain.enums.StockStatus;
import com.mandi.common.web.Idempotent;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Purchases of the active firm (PRD 9, 10, 19.2, 20). Each action needs its permission.
 */
@RestController
@RequestMapping(PurchaseController.PATH)
@Tag(name = "Purchases")
public class PurchaseController {

    static final String PATH = "/api/v1/purchases";

    private final GetPurchaseSettingsUseCase settings;
    private final ListPurchasesUseCase list;
    private final GetPurchaseUseCase get;
    private final FindSameParchiUseCase sameParchi;
    private final CreatePurchaseDraftUseCase create;
    private final UpdatePurchaseDraftUseCase update;
    private final DeletePurchaseDraftUseCase delete;
    private final ConfirmPurchaseUseCase confirm;
    private final CancelPurchaseUseCase cancel;
    private final UpdatePurchaseDetailsUseCase details;
    private final RecordPurchasePrintUseCase print;
    private final ReceivePurchaseStockUseCase receive;
    private final GetPurchaseSettingsBundleUseCase bundle;
    private final CancelStockReceiptUseCase cancelReceipt;
    private final SessionAuth session;
    private final PurchaseApiMapper mapper;

    public PurchaseController(GetPurchaseSettingsUseCase settings, ListPurchasesUseCase list, GetPurchaseUseCase get,
                              FindSameParchiUseCase sameParchi,
                              CreatePurchaseDraftUseCase create, UpdatePurchaseDraftUseCase update,
                              DeletePurchaseDraftUseCase delete, ConfirmPurchaseUseCase confirm,
                              CancelPurchaseUseCase cancel, UpdatePurchaseDetailsUseCase details,
                              RecordPurchasePrintUseCase print, ReceivePurchaseStockUseCase receive,
                              CancelStockReceiptUseCase cancelReceipt, GetPurchaseSettingsBundleUseCase bundle,
                              SessionAuth session, PurchaseApiMapper mapper) {
        this.settings = settings;
        this.list = list;
        this.get = get;
        this.sameParchi = sameParchi;
        this.create = create;
        this.update = update;
        this.delete = delete;
        this.confirm = confirm;
        this.cancel = cancel;
        this.details = details;
        this.print = print;
        this.receive = receive;
        this.bundle = bundle;
        this.cancelReceipt = cancelReceipt;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping("/settings-bundle")
    @Operation(summary = "The offline calculator's settings: the firm's mandis and crops and today's rules for each")
    public ResponseEntity<ApiEnvelope<PurchaseSettingsBundleResponse>> settingsBundle(HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(bundle.get(new PurchaseSettingsBundleQuery(session.activeFirmId(http), userId))));
    }

    @GetMapping("/settings")
    @Operation(summary = "The rules a purchase in this mandi (and crop) calculates with on a date (default today)")
    public ResponseEntity<ApiEnvelope<PurchaseSettingsResponse>> settings(
            @RequestParam UUID mandiId, @RequestParam(required = false) UUID cropId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(settings.get(
                new PurchaseSettingsQuery(session.activeFirmId(http), userId, mandiId, cropId, date))));
    }

    @GetMapping
    @Operation(summary = "One page of the purchase register, newest first, filtered; export=true: every row that matches (at most 10,000)")
    public ResponseEntity<ApiEnvelope<PurchaseListResponse>> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID mandiId, @RequestParam(required = false) UUID cropId,
            @RequestParam(required = false) UUID farmerId, @RequestParam(required = false) String q,
            @RequestParam(required = false) DocumentStatus status,
            @RequestParam(required = false) PaymentStatus paymentStatus,
            @RequestParam(required = false) StockStatus stockStatus,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
            @RequestParam(defaultValue = "false") boolean export,
            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new PurchasesQuery(session.activeFirmId(http), userId, from, to,
                mandiId, cropId, farmerId, q, status, paymentStatus, stockStatus, page, size, export))));
    }

    @GetMapping("/same-parchi")
    @Operation(summary = "Other purchases with this Boli Parchi No. in the same mandi and financial year (to warn, never to refuse)")
    public ResponseEntity<ApiEnvelope<SameParchiResponse>> sameParchi(
            @RequestParam UUID mandiId, @RequestParam String number,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) UUID exceptId, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(sameParchi.find(
                new SameParchiQuery(session.activeFirmId(http), userId, mandiId, number, date, exceptId))));
    }

    @GetMapping("/{id}")
    @Operation(summary = "One purchase with its lines, receipts, payments and linked expenses")
    public ResponseEntity<ApiEnvelope<PurchaseResponse>> get(@PathVariable UUID id, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(get.get(new PurchaseQuery(session.activeFirmId(http), userId, id))));
    }

    @PostMapping
    @Idempotent
    @Operation(summary = "Save a new purchase as a draft (no number, no balance, no stock)")
    public ResponseEntity<ApiEnvelope<PurchaseResponse>> create(@Valid @RequestBody SavePurchaseRequest request,
                                                                HttpServletRequest http) {
        long userId = session.requireUserId();
        PurchaseResult created = create.create(mapper.toCommand(request, userId, session.activeFirmId(http), null));
        return Responses.created(URI.create(PATH + "/" + created.id()), mapper.toResponse(created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change a draft (its creator or an owner)")
    public ResponseEntity<ApiEnvelope<PurchaseResponse>> update(@PathVariable UUID id,
                                                                @Valid @RequestBody SavePurchaseRequest request,
                                                                HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(update.update(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a draft (its creator or an owner)")
    public ResponseEntity<Void> delete(@PathVariable UUID id, HttpServletRequest http) {
        long userId = session.requireUserId();
        delete.delete(new PurchaseRefCommand(session.activeFirmId(http), userId, id));
        return Responses.noContent();
    }

    @PostMapping("/{id}/confirm")
    @Idempotent
    @Operation(summary = "Confirm a saved draft: number, recalculation, books, stock and linked expenses")
    public ResponseEntity<ApiEnvelope<PurchaseResponse>> confirm(@PathVariable UUID id,
                                                                 @Valid @RequestBody ConfirmPurchaseRequest request,
                                                                 HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(confirm.confirm(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }

    @PostMapping("/{id}/cancel")
    @Idempotent
    @Operation(summary = "Cancel a confirmed purchase with a reason, reversing everything it did")
    public ResponseEntity<ApiEnvelope<PurchaseResponse>> cancel(@PathVariable UUID id,
                                                                @Valid @RequestBody CancelPurchaseRequest request,
                                                                HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(cancel.cancel(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }

    @PostMapping("/{id}/receipts")
    @Idempotent
    @Operation(summary = "Receive grain of a confirmed purchase into a godown, in full or in part")
    public ResponseEntity<ApiEnvelope<PurchaseResponse>> receive(@PathVariable UUID id,
                                                                 @Valid @RequestBody ReceiveStockRequest request,
                                                                 HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(receive.receive(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }

    @PostMapping("/{id}/receipts/{receiptId}/cancel")
    @Idempotent
    @Operation(summary = "Cancel one stock receipt with a reason; its stock goes back out")
    public ResponseEntity<ApiEnvelope<PurchaseResponse>> cancelReceipt(@PathVariable UUID id, @PathVariable UUID receiptId,
                                                                       @Valid @RequestBody CancelPurchaseRequest request,
                                                                       HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(cancelReceipt.cancel(
                mapper.toReceiptCommand(request, userId, session.activeFirmId(http), id, receiptId))));
    }

    @PutMapping("/{id}/details")
    @Operation(summary = "Change the record-only details of a confirmed purchase (never an amount)")
    public ResponseEntity<ApiEnvelope<PurchaseResponse>> details(@PathVariable UUID id,
                                                                 @Valid @RequestBody PurchaseDetailsRequest request,
                                                                 HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(details.update(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }

    @PostMapping("/{id}/print")
    @Operation(summary = "Log a print or reprint of the purchase bill")
    public ResponseEntity<Void> print(@PathVariable UUID id, @RequestBody(required = false) PrintPurchaseRequest request,
                                      HttpServletRequest http) {
        long userId = session.requireUserId();
        print.printed(mapper.toCommand(request, userId, session.activeFirmId(http), id));
        return Responses.noContent();
    }
}
