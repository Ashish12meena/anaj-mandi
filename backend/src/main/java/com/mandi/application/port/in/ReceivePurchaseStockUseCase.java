package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.PurchaseResult;
import com.mandi.application.port.in.dto.ReceiveStockCommand;

/** Receive a confirmed purchase's grain into a godown, in full or in part (PRD 11.2). */
public interface ReceivePurchaseStockUseCase {
    PurchaseResult receive(ReceiveStockCommand command);
}
