package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CancelFarmerPaymentCommand;
import com.mandi.application.port.in.dto.FarmerPaymentResult;

/** Cancel a farmer payment with a reason: the farmer is owed it again and the money is back (PRD 20.3). Owner only. */
public interface CancelFarmerPaymentUseCase {

    FarmerPaymentResult cancel(CancelFarmerPaymentCommand command);
}
