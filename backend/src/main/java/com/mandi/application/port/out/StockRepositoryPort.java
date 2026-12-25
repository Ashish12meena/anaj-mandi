package com.mandi.application.port.out;

import java.util.List;
import java.util.Optional;

import com.mandi.domain.entity.stock.StockBalance;
import com.mandi.domain.entity.stock.StockMovement;
import com.mandi.domain.enums.StockSourceType;

/** Stock movements and balances (db/migration/V1_09__stock.sql). Only StockLedger writes. */
public interface StockRepositoryPort {

    StockMovement saveMovement(StockMovement movement);

    /** The balance of a godown + crop, created at zero if missing, locked until the transaction ends. */
    StockBalance lockBalance(long firmId, long godownId, long cropId);

    StockBalance saveBalance(StockBalance balance);

    Optional<StockBalance> findBalance(long firmId, long godownId, long cropId);

    /** The movement a record made (not a reversal). */
    Optional<StockMovement> findMovement(long firmId, StockSourceType sourceType, long sourceId);

    /** Every movement a record made (not reversals), e.g. a transfer's out and in. */
    List<StockMovement> findMovements(long firmId, StockSourceType sourceType, long sourceId);
}
