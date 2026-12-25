package com.mandi.application.service.stock;

import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.mandi.application.port.in.dto.BagCorrectionResult;
import com.mandi.application.port.in.dto.StockAdjustmentResult;
import com.mandi.application.port.in.dto.StockResult;
import com.mandi.application.port.in.dto.StockTransferResult;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.StockRepositoryPort;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.stock.StockAdjustment;
import com.mandi.domain.entity.stock.StockBagCorrection;
import com.mandi.domain.entity.stock.StockMovement;
import com.mandi.domain.entity.stock.StockTransfer;
import com.mandi.domain.enums.MovementType;
import com.mandi.domain.enums.StockSourceType;

/** Godown and crop names for the stock results, and a transfer's or adjustment's result. */
@Component
class StockViews {

    private final GodownRepositoryPort godowns;
    private final CropRepositoryPort crops;
    private final StockRepositoryPort stock;

    StockViews(GodownRepositoryPort godowns, CropRepositoryPort crops, StockRepositoryPort stock) {
        this.godowns = godowns;
        this.crops = crops;
        this.stock = stock;
    }

    /** Every godown of the firm, active or not, by id. */
    Map<Long, StockResult.Godown> godowns(long firmId) {
        return godowns.findAll(firmId).stream().collect(Collectors.toMap(Godown::getId, StockViews::godown));
    }

    Map<Long, StockResult.Crop> crops(Collection<Long> ids) {
        return crops.findAllById(ids).stream().collect(Collectors.toMap(Crop::getId, StockViews::crop,
                (a, b) -> a));
    }

    StockTransferResult transfer(long firmId, StockTransfer t) {
        Map<Long, StockResult.Godown> names = godowns(firmId);
        // What moved: the value that came into the other godown (all of the holding's value when it
        // took everything left), not quantity x average cost rounded again.
        StockMovement in = stock.findMovements(firmId, StockSourceType.STOCK_TRANSFER, t.getId()).stream()
                .filter(m -> m.getMovementType() == MovementType.TRANSFER_IN).findFirst()
                .orElseThrow(() -> new IllegalStateException("Transfer " + t.getId() + " has no stock movement"));
        return new StockTransferResult(t.getPublicId(), t.getTransferDate(), crop(t.getCropId()),
                names.get(t.getFromGodownId()), names.get(t.getToGodownId()), t.getQuantityKg(), t.getBagCount(),
                t.getCostPerKg(), in.getTotalCost(), t.getNotes(), t.getStatus(), t.getCreatedAt(), t.getCancelledAt(),
                t.getCancelReason());
    }

    StockAdjustmentResult adjustment(long firmId, StockAdjustment a) {
        return new StockAdjustmentResult(a.getPublicId(), a.getAdjustmentDate(), godowns(firmId).get(a.getGodownId()),
                crop(a.getCropId()), a.getQuantityKg(), a.getCostPerKg(), a.getValue(), a.getReason(), a.getNotes(),
                a.getStatus(), a.getCreatedAt(), a.getCancelledAt(), a.getCancelReason());
    }

    BagCorrectionResult bagCorrection(long firmId, StockBagCorrection b) {
        return new BagCorrectionResult(b.getPublicId(), b.getCorrectionDate(), godowns(firmId).get(b.getGodownId()),
                crop(b.getCropId()), b.getOldCount(), b.getNewCount(), b.getReason(), b.getNotes(), b.getStatus(),
                b.getCreatedAt(), b.getCancelledAt(), b.getCancelReason());
    }

    private StockResult.Crop crop(long cropId) {
        return crops(java.util.List.of(cropId)).get(cropId);
    }

    static StockResult.Godown godown(Godown g) {
        return new StockResult.Godown(g.getPublicId(), g.getName());
    }

    static StockResult.Crop crop(Crop c) {
        return new StockResult.Crop(c.getPublicId(), c.getNameEn(), c.getNameHi());
    }

    static <T> Map<Long, T> byId(Collection<T> items, Function<T, Long> id) {
        return items.stream().collect(Collectors.toMap(id, Function.identity(), (a, b) -> a));
    }
}
