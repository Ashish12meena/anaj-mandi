package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CancelStockReceiptCommand;
import com.mandi.application.port.in.dto.PurchaseResult;

/** Cancel one stock receipt of a purchase with a reason: its stock goes back out (owner only, PRD 20.3). */
public interface CancelStockReceiptUseCase {
    PurchaseResult cancel(CancelStockReceiptCommand command);
}
