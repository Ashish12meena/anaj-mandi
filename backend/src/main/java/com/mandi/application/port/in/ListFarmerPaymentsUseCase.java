package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FarmerPaymentsQuery;
import com.mandi.application.port.in.dto.FarmerPaymentListResult;

/** The farmer payment register (PRD 19.2), one page, newest first. */
public interface ListFarmerPaymentsUseCase {

    FarmerPaymentListResult list(FarmerPaymentsQuery query);
}
