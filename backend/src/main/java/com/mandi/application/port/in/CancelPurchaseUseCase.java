package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CancelPurchaseCommand;
import com.mandi.application.port.in.dto.PurchaseResult;

/** Cancel a confirmed purchase with a reason, reversing everything it did (owner only, PRD 20.3). */
public interface CancelPurchaseUseCase {

    PurchaseResult cancel(CancelPurchaseCommand command);
}
