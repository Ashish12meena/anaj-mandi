package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SavePurchaseCommand;
import com.mandi.application.port.in.dto.PurchaseResult;

/** Save a new purchase as a draft: no number, no balance, no stock (PRD 9.2). */
public interface CreatePurchaseDraftUseCase {

    PurchaseResult create(SavePurchaseCommand command);
}
