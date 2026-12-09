package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CancelStockAdjustmentCommand;
import com.mandi.application.port.in.dto.StockAdjustmentResult;

/** Cancel a stock adjustment with a reason: the stock and the books go back (PRD 20.3). Owner only. */
public interface CancelStockAdjustmentUseCase {

    StockAdjustmentResult cancel(CancelStockAdjustmentCommand command);
}
