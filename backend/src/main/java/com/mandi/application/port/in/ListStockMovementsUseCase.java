package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.StockMovementListResult;
import com.mandi.application.port.in.dto.StockMovementsQuery;

/** One page of the stock movement register, newest first (PRD 11.6, 17.2, 19.3). */
public interface ListStockMovementsUseCase {

    StockMovementListResult list(StockMovementsQuery query);
}
