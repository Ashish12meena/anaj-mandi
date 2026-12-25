package com.mandi.api.v1.stock.mapper;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.stock.dto.request.CancelStockRecordRequest;
import com.mandi.api.v1.stock.dto.request.RecordBagCorrectionRequest;
import com.mandi.api.v1.stock.dto.request.RecordStockAdjustmentRequest;
import com.mandi.api.v1.stock.dto.request.RecordStockTransferRequest;
import com.mandi.api.v1.stock.dto.response.BagCorrectionResponse;
import com.mandi.api.v1.stock.dto.response.StockAdjustmentResponse;
import com.mandi.api.v1.stock.dto.response.StockMovementListResponse;
import com.mandi.api.v1.stock.dto.response.StockResponse;
import com.mandi.api.v1.stock.dto.response.StockTransferResponse;
import com.mandi.application.port.in.dto.BagCorrectionResult;
import com.mandi.application.port.in.dto.CancelBagCorrectionCommand;
import com.mandi.application.port.in.dto.CancelStockAdjustmentCommand;
import com.mandi.application.port.in.dto.RecordBagCorrectionCommand;
import com.mandi.application.port.in.dto.CancelStockTransferCommand;
import com.mandi.application.port.in.dto.RecordStockAdjustmentCommand;
import com.mandi.application.port.in.dto.RecordStockTransferCommand;
import com.mandi.application.port.in.dto.StockAdjustmentResult;
import com.mandi.application.port.in.dto.StockMovementListResult;
import com.mandi.application.port.in.dto.StockResult;
import com.mandi.application.port.in.dto.StockTransferResult;

@Component
public class StockApiMapper {

    public RecordStockTransferCommand toCommand(RecordStockTransferRequest r, long actorUserId, Long firmId) {
        return new RecordStockTransferCommand(firmId, actorUserId, r.transferDate(), r.cropId(), r.fromGodownId(),
                r.toGodownId(), r.quantityKg(), r.bagCount(), r.notes());
    }

    public CancelStockTransferCommand toTransferCancel(CancelStockRecordRequest r, long actorUserId, Long firmId, UUID id) {
        return new CancelStockTransferCommand(firmId, actorUserId, id, r.reason());
    }

    public RecordStockAdjustmentCommand toCommand(RecordStockAdjustmentRequest r, long actorUserId, Long firmId) {
        return new RecordStockAdjustmentCommand(firmId, actorUserId, r.adjustmentDate(), r.godownId(), r.cropId(),
                r.quantityKg(), r.reason(), r.notes());
    }

    public CancelStockAdjustmentCommand toAdjustmentCancel(CancelStockRecordRequest r, long actorUserId, Long firmId, UUID id) {
        return new CancelStockAdjustmentCommand(firmId, actorUserId, id, r.reason());
    }

    public StockResponse toResponse(StockResult r) {
        return new StockResponse(r.holdings().stream().map(h -> new StockResponse.Holding(godown(h.godown()), crop(h.crop()),
                        text(h.quantityKg()), h.bagCount(), text(h.avgCostPerKg()), text(h.value()))).toList(),
                r.awaiting().stream().map(a -> new StockResponse.Awaiting(a.purchaseId(), a.purchaseNo(), a.lotRef(), a.purchaseDate(),
                        a.farmerId(), a.farmerName(), godown(a.godown()), crop(a.crop()), text(a.netWeightKg()),
                        text(a.receivedKg()), text(a.pendingKg()))).toList());
    }

    public StockMovementListResponse toResponse(StockMovementListResult r) {
        return new StockMovementListResponse(r.items().stream().map(m -> new StockMovementListResponse.Movement(
                m.date(), m.type(), godown(m.godown()), crop(m.crop()), text(m.quantityKg()), m.bagCount(),
                text(m.costPerKg()), text(m.value()), text(m.balanceKg()), m.sourceKind(), m.sourceId(), m.ref(),
                godown(m.otherGodown()), m.reason(), m.bagReason(), m.sourceStatus(), m.reversal())).toList(),
                r.total(), r.page(), r.size());
    }

    public StockTransferResponse toResponse(StockTransferResult t) {
        return new StockTransferResponse(t.id(), t.transferDate(), crop(t.crop()), godown(t.fromGodown()),
                godown(t.toGodown()), text(t.quantityKg()), t.bagCount(), text(t.costPerKg()), text(t.value()), t.notes(),
                t.status(), t.createdAt(), t.cancelledAt(), t.cancelReason());
    }

    public StockAdjustmentResponse toResponse(StockAdjustmentResult a) {
        return new StockAdjustmentResponse(a.id(), a.adjustmentDate(), godown(a.godown()), crop(a.crop()),
                text(a.quantityKg()), text(a.costPerKg()), text(a.value()), a.reason(), a.notes(), a.status(),
                a.createdAt(), a.cancelledAt(), a.cancelReason());
    }

    public RecordBagCorrectionCommand toCommand(RecordBagCorrectionRequest r, long actorUserId, Long firmId) {
        return new RecordBagCorrectionCommand(firmId, actorUserId, r.godownId(), r.cropId(), r.countedBags(),
                r.expectedBags(), r.reason(), r.notes());
    }

    public CancelBagCorrectionCommand toBagCorrectionCancel(CancelStockRecordRequest r, long actorUserId, Long firmId, UUID id) {
        return new CancelBagCorrectionCommand(firmId, actorUserId, id, r.reason());
    }

    public BagCorrectionResponse toResponse(BagCorrectionResult b) {
        return new BagCorrectionResponse(b.id(), b.correctionDate(), godown(b.godown()), crop(b.crop()), b.oldCount(),
                b.newCount(), b.reason(), b.notes(), b.status(), b.createdAt(), b.cancelledAt(), b.cancelReason());
    }

    private static StockResponse.Godown godown(StockResult.Godown g) {
        return g == null ? null : new StockResponse.Godown(g.id(), g.name());
    }

    private static StockResponse.Crop crop(StockResult.Crop c) {
        return c == null ? null : new StockResponse.Crop(c.id(), c.nameEn(), c.nameHi());
    }

    private static String text(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }
}
