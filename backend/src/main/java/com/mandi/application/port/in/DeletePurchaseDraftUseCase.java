package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.PurchaseRefCommand;

/** Delete a draft (its creator or an owner, PRD 20.2). */
public interface DeletePurchaseDraftUseCase {

    void delete(PurchaseRefCommand command);
}
