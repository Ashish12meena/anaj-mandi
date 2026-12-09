package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CancelStockTransferCommand;
import com.mandi.application.port.in.dto.StockTransferResult;

/** Cancel a stock transfer with a reason: the grain goes back to the godown it came from (PRD 20.3). Owner only. */
public interface CancelStockTransferUseCase {

    StockTransferResult cancel(CancelStockTransferCommand command);
}
