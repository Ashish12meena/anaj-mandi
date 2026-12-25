package com.mandi.api.v1.stock.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.application.port.in.dto.StockMovementListResult.SourceKind;
import com.mandi.domain.enums.AdjustmentReason;
import com.mandi.domain.enums.BagCorrectionReason;
import com.mandi.domain.enums.MovementType;
import com.mandi.domain.enums.RecordStatus;

/**
 * One page of the stock movement register, newest first. {@code quantityKg}, {@code bagCount} and
 * {@code value} are signed (+ in, - out); {@code balanceKg} is the godown + crop after the movement.
 * {@code sourceKind} / {@code sourceId}: the purchase, sale, transfer, adjustment or opening balance
 * entry it belongs to; {@code ref} the purchase or sale number; {@code otherGodown} a transfer's other
 * end; {@code reason} an adjustment's; {@code bagReason} a bag correction's (zero kg and value); {@code sourceStatus} a transfer's or adjustment's.
 */
public record StockMovementListResponse(List<Movement> items, long total, int page, int size) {

    public record Movement(LocalDate date, MovementType type, StockResponse.Godown godown, StockResponse.Crop crop,
                           String quantityKg, Integer bagCount, String costPerKg, String value, String balanceKg,
                           SourceKind sourceKind, UUID sourceId, String ref, StockResponse.Godown otherGodown,
                           AdjustmentReason reason, BagCorrectionReason bagReason, RecordStatus sourceStatus, boolean reversal) {
    }
}
