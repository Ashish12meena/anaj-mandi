package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FarmerOpenBillsQuery;
import com.mandi.application.port.in.dto.FarmerOpenBillsResult;

/** Bills still owed to farmers, oldest first: what a payment can settle (PRD 12.3). */
public interface ListFarmerOpenBillsUseCase {

    FarmerOpenBillsResult list(FarmerOpenBillsQuery query);
}
