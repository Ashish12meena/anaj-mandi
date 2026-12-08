package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.PurchasesQuery;
import com.mandi.application.port.in.dto.PurchaseListResult;

/** One page of the purchase register, filtered (PRD 19.2). */
public interface ListPurchasesUseCase {

    PurchaseListResult list(PurchasesQuery query);
}
