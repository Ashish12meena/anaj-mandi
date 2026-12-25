package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.AdjustmentReason;
import com.mandi.domain.enums.BagCorrectionReason;
import com.mandi.domain.enums.MovementType;
import com.mandi.domain.enums.RecordStatus;

/** One page of the stock movement register, newest first. */
public record StockMovementListResult(List<Movement> items, long total, int page, int size) {

    /** What made a movement. */
    public enum SourceKind { PURCHASE, SALE, TRANSFER, ADJUSTMENT, OPENING_BALANCE, BAG_CORRECTION }

    /**
     * One movement: {@code quantityKg}, {@code bagCount} and {@code value} are signed (+ in, - out);
     * {@code balanceKg}: the godown + crop after it. {@code sourceId}: the purchase, sale, transfer,
     * adjustment or opening balance entry it belongs to; {@code ref}: the purchase or sale number.
     * {@code otherGodown}: a transfer's other end; {@code reason}: an adjustment's; {@code bagReason}:
     * a bag correction's (its quantity and value are zero);
     * {@code sourceStatus}: a transfer's or adjustment's, so the register can offer to cancel it.
     * {@code reversal}: the movement a cancellation made.
     */
    public record Movement(LocalDate date, MovementType type, StockResult.Godown godown, StockResult.Crop crop,
                           BigDecimal quantityKg, Integer bagCount, BigDecimal costPerKg, BigDecimal value,
                           BigDecimal balanceKg, SourceKind sourceKind, UUID sourceId, String ref,
                           StockResult.Godown otherGodown, AdjustmentReason reason, BagCorrectionReason bagReason, RecordStatus sourceStatus,
                           boolean reversal) {
    }
}
