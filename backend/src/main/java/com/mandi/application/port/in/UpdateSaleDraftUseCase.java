package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SaleResult;
import com.mandi.application.port.in.dto.SaveSaleCommand;

/** Change a draft (its creator or an owner, PRD 20.2). */
public interface UpdateSaleDraftUseCase {
    SaleResult update(SaveSaleCommand command);
}
