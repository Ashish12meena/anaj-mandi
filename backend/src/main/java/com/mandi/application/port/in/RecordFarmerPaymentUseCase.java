package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.RecordFarmerPaymentCommand;
import com.mandi.application.port.in.dto.FarmerPaymentResult;

/** Record money paid to a farmer and apply it to their bills (PRD 12.2-12.3). */
public interface RecordFarmerPaymentUseCase {

    FarmerPaymentResult record(RecordFarmerPaymentCommand command);
}
