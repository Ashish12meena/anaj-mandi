package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.StockQuery;
import com.mandi.application.port.in.dto.StockResult;

/** What each godown holds of each crop, and grain bought but not yet received (PRD 11.1-11.3, 19.3). */
public interface GetStockUseCase {

    StockResult get(StockQuery query);
}
