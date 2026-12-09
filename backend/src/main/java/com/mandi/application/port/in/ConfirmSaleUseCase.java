package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ConfirmSaleCommand;
import com.mandi.application.port.in.dto.SaleResult;

/** Confirm a saved draft: stock check, number, books, stock out, linked expenses, client advances (PRD 14.5). */
public interface ConfirmSaleUseCase {
    SaleResult confirm(ConfirmSaleCommand command);
}
