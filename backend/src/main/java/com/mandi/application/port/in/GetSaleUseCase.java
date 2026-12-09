package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SaleQuery;
import com.mandi.application.port.in.dto.SaleResult;

/** One sale with everything its screen and bill show (PRD 14.5). */
public interface GetSaleUseCase {
    SaleResult get(SaleQuery query);
}
