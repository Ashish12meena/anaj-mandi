package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FarmerPaymentQuery;
import com.mandi.application.port.in.dto.FarmerPaymentResult;

/** One farmer payment with the bills it settled. */
public interface GetFarmerPaymentUseCase {

    FarmerPaymentResult get(FarmerPaymentQuery query);
}
