package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ConfirmPurchaseCommand;
import com.mandi.application.port.in.dto.PurchaseResult;

/** Confirm a draft: number, recalculation, books, stock, linked expenses, all or nothing (PRD 9.8). */
public interface ConfirmPurchaseUseCase {

    PurchaseResult confirm(ConfirmPurchaseCommand command);
}
