package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CancelSaleCommand;
import com.mandi.application.port.in.dto.SaleResult;

/** Cancel a confirmed sale with a reason, reversing everything it did (owner only, PRD 20.3). */
public interface CancelSaleUseCase {
    SaleResult cancel(CancelSaleCommand command);
}
