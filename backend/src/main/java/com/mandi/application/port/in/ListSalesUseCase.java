package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SaleListResult;
import com.mandi.application.port.in.dto.SalesQuery;

/** One page of the sale register (PRD 19.4). */
public interface ListSalesUseCase {
    SaleListResult list(SalesQuery query);
}
