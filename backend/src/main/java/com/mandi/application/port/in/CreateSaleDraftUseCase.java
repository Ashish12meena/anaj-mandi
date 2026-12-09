package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SaleResult;
import com.mandi.application.port.in.dto.SaveSaleCommand;

/** Save a new sale as a draft: no number, no balance, no stock (PRD 20.2). */
public interface CreateSaleDraftUseCase {
    SaleResult create(SaveSaleCommand command);
}
