package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.PurchaseQuery;
import com.mandi.application.port.in.dto.PurchaseResult;

/** One purchase with everything its screen and bill show (PRD 10.1). */
public interface GetPurchaseUseCase {

    PurchaseResult get(PurchaseQuery query);
}
