package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.PurchaseSettingsQuery;
import com.mandi.application.port.in.dto.PurchaseSettingsResult;

/** The rules in force for a purchase on a date: what the live preview calculates with (PRD 9.2 step 6). */
public interface GetPurchaseSettingsUseCase {

    PurchaseSettingsResult get(PurchaseSettingsQuery query);
}
