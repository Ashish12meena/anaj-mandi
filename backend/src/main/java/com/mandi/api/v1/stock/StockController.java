package com.mandi.api.v1.stock;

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
import com.mandi.api.v1.stock.dto.request.CancelStockRecordRequest;
import com.mandi.api.v1.stock.dto.request.RecordBagCorrectionRequest;
import com.mandi.api.v1.stock.dto.request.RecordStockAdjustmentRequest;
import com.mandi.api.v1.stock.dto.request.RecordStockTransferRequest;
import com.mandi.api.v1.stock.dto.response.BagCorrectionResponse;
import com.mandi.api.v1.stock.dto.response.StockAdjustmentResponse;
import com.mandi.api.v1.stock.dto.response.StockMovementListResponse;
import com.mandi.api.v1.stock.dto.response.StockResponse;
import com.mandi.api.v1.stock.dto.response.StockTransferResponse;
import com.mandi.api.v1.stock.mapper.StockApiMapper;
import com.mandi.application.port.in.CancelBagCorrectionUseCase;
import com.mandi.application.port.in.CancelStockAdjustmentUseCase;
import com.mandi.application.port.in.CancelStockTransferUseCase;
import com.mandi.application.port.in.GetStockUseCase;
import com.mandi.application.port.in.ListStockMovementsUseCase;
import com.mandi.application.port.in.RecordBagCorrectionUseCase;
import com.mandi.application.port.in.RecordStockAdjustmentUseCase;
import com.mandi.application.port.in.RecordStockTransferUseCase;
import com.mandi.application.port.in.dto.BagCorrectionResult;
import com.mandi.application.port.in.dto.StockAdjustmentResult;
import com.mandi.application.port.in.dto.StockMovementsQuery;
import com.mandi.application.port.in.dto.StockQuery;
import com.mandi.application.port.in.dto.StockTransferResult;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.common.web.Idempotent;
import com.mandi.domain.enums.MovementType;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Stock of the active firm (PRD 11, 19.3): holdings, the movement register, transfers between
 * godowns (any member) and adjustments. Only an owner cancels a transfer or adjustment.
 */
@RestController
@RequestMapping(StockController.PATH)
@Tag(name = "Stock")
public class StockController {

    static final String PATH = "/api/v1/stock";

    private final GetStockUseCase stock;
    private final ListStockMovementsUseCase movements;
    private final RecordStockTransferUseCase transfer;
    private final CancelStockTransferUseCase cancelTransfer;
    private final RecordStockAdjustmentUseCase adjust;
    private final CancelStockAdjustmentUseCase cancelAdjustment;
    private final RecordBagCorrectionUseCase correctBags;
    private final CancelBagCorrectionUseCase cancelBagCorrection;
    private final SessionAuth session;
    private final StockApiMapper mapper;

    public StockController(GetStockUseCase stock, ListStockMovementsUseCase movements, RecordStockTransferUseCase transfer,
                           CancelStockTransferUseCase cancelTransfer, RecordStockAdjustmentUseCase adjust,
                           CancelStockAdjustmentUseCase cancelAdjustment, RecordBagCorrectionUseCase correctBags,
                           CancelBagCorrectionUseCase cancelBagCorrection, SessionAuth session, StockApiMapper mapper) {
        this.stock = stock;
        this.movements = movements;
        this.transfer = transfer;
        this.cancelTransfer = cancelTransfer;
        this.adjust = adjust;
        this.cancelAdjustment = cancelAdjustment;
        this.correctBags = correctBags;
        this.cancelBagCorrection = cancelBagCorrection;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "What each godown holds of each crop, and grain bought but not yet received")
    public ResponseEntity<ApiEnvelope<StockResponse>> get(@RequestParam(required = false) UUID godownId,
                                                          @RequestParam(required = false) UUID cropId,
                                                          HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(stock.get(new StockQuery(session.activeFirmId(http), userId, godownId,
                cropId))));
    }

    @GetMapping("/movements")
    @Operation(summary = "One page of the stock movement register, newest first, filtered; export=true: every row that matches (at most 10,000)")
    public ResponseEntity<ApiEnvelope<StockMovementListResponse>> movements(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID godownId, @RequestParam(required = false) UUID cropId,
            @RequestParam(required = false) MovementType type,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
            @RequestParam(defaultValue = "false") boolean export,
            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(movements.list(new StockMovementsQuery(session.activeFirmId(http), userId,
                from, to, godownId, cropId, type, page, size, export))));
    }

    @PostMapping("/transfers")
    @Idempotent
    @Operation(summary = "Move a crop from one godown to another at its average cost")
    public ResponseEntity<ApiEnvelope<StockTransferResponse>> transfer(@Valid @RequestBody RecordStockTransferRequest request,
                                                                       HttpServletRequest http) {
        long userId = session.requireUserId();
        StockTransferResult saved = transfer.record(mapper.toCommand(request, userId, session.activeFirmId(http)));
        return Responses.created(URI.create(PATH + "/transfers/" + saved.id()), mapper.toResponse(saved));
    }

    @PostMapping("/transfers/{id}/cancel")
    @Idempotent
    @Operation(summary = "Cancel a stock transfer with a reason: the grain goes back")
    public ResponseEntity<ApiEnvelope<StockTransferResponse>> cancelTransfer(@PathVariable UUID id,
                                                                             @Valid @RequestBody CancelStockRecordRequest request,
                                                                             HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(cancelTransfer.cancel(mapper.toTransferCancel(request, userId,
                session.activeFirmId(http), id))));
    }

    @PostMapping("/adjustments")
    @Idempotent
    @Operation(summary = "Correct a godown's stock up or down at its average cost")
    public ResponseEntity<ApiEnvelope<StockAdjustmentResponse>> adjust(@Valid @RequestBody RecordStockAdjustmentRequest request,
                                                                       HttpServletRequest http) {
        long userId = session.requireUserId();
        StockAdjustmentResult saved = adjust.record(mapper.toCommand(request, userId, session.activeFirmId(http)));
        return Responses.created(URI.create(PATH + "/adjustments/" + saved.id()), mapper.toResponse(saved));
    }

    @PostMapping("/adjustments/{id}/cancel")
    @Idempotent
    @Operation(summary = "Cancel a stock adjustment with a reason: stock and books go back")
    public ResponseEntity<ApiEnvelope<StockAdjustmentResponse>> cancelAdjustment(@PathVariable UUID id,
                                                                                 @Valid @RequestBody CancelStockRecordRequest request,
                                                                                 HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(cancelAdjustment.cancel(mapper.toAdjustmentCancel(request, userId,
                session.activeFirmId(http), id))));
    }

    @PostMapping("/bag-corrections")
    @Idempotent
    @Operation(summary = "Set a godown's bag count to the full bags counted; weight and value stay")
    public ResponseEntity<ApiEnvelope<BagCorrectionResponse>> correctBags(@Valid @RequestBody RecordBagCorrectionRequest request,
                                                                          HttpServletRequest http) {
        long userId = session.requireUserId();
        BagCorrectionResult saved = correctBags.record(mapper.toCommand(request, userId, session.activeFirmId(http)));
        return Responses.created(URI.create(PATH + "/bag-corrections/" + saved.id()), mapper.toResponse(saved));
    }

    @PostMapping("/bag-corrections/{id}/cancel")
    @Idempotent
    @Operation(summary = "Cancel a bag count correction with a reason: its difference is taken back")
    public ResponseEntity<ApiEnvelope<BagCorrectionResponse>> cancelBagCorrection(@PathVariable UUID id,
                                                                                  @Valid @RequestBody CancelStockRecordRequest request,
                                                                                  HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(cancelBagCorrection.cancel(mapper.toBagCorrectionCancel(request, userId,
                session.activeFirmId(http), id))));
    }
}
