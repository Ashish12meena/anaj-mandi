package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SavePurchaseCommand;
import com.mandi.application.port.in.dto.PurchaseResult;

/** Change a draft (its creator or an owner, PRD 20.2). */
public interface UpdatePurchaseDraftUseCase {

    PurchaseResult update(SavePurchaseCommand command);
}
