package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.UpdatePurchaseDetailsCommand;
import com.mandi.application.port.in.dto.PurchaseResult;

/** Change the record-only details of a confirmed purchase (PRD 9.9). */
public interface UpdatePurchaseDetailsUseCase {

    PurchaseResult update(UpdatePurchaseDetailsCommand command);
}
