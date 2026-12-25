package com.mandi.application.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.stock.StockAdjustment;
import com.mandi.domain.entity.stock.StockBagCorrection;
import com.mandi.domain.entity.stock.StockBalance;
import com.mandi.domain.entity.stock.StockTransfer;

/**
 * Stock transfers, adjustments and bag corrections (db/migration/V1_09__stock.sql), and the stock screens' reads: holdings and
 * the movement register. Movements and balances themselves are written only by StockLedger.
 */
public interface StockRecordRepositoryPort {

    StockTransfer saveTransfer(StockTransfer transfer);

    /** The transfer, locked until the transaction ends (cancelling it). */
    Optional<StockTransfer> lockTransfer(long firmId, UUID publicId);

    List<StockTransfer> findTransfersById(long firmId, Collection<Long> ids);

    StockAdjustment saveAdjustment(StockAdjustment adjustment);

    /** The adjustment, locked until the transaction ends (cancelling it). */
    Optional<StockAdjustment> lockAdjustment(long firmId, UUID publicId);

    List<StockAdjustment> findAdjustmentsById(long firmId, Collection<Long> ids);

    StockBagCorrection saveBagCorrection(StockBagCorrection correction);

    /** The bag correction, locked until the transaction ends (cancelling it). */
    Optional<StockBagCorrection> lockBagCorrection(long firmId, UUID publicId);

    List<StockBagCorrection> findBagCorrectionsById(long firmId, Collection<Long> ids);

    /** What each godown holds of each crop, above zero only; a null filter is not applied. */
    List<StockBalance> findHoldings(long firmId, Long godownId, Long cropId);

    /** One page of the movement register, newest first. */
    StockMovementPage searchMovements(long firmId, StockMovementCriteria criteria);
}
