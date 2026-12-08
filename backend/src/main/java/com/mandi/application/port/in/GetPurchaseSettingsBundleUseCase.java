package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.PurchaseSettingsBundleQuery;
import com.mandi.application.port.in.dto.PurchaseSettingsBundleResult;

/** Everything the offline purchase calculator needs for the active firm, for today (PRD 9.10). */
public interface GetPurchaseSettingsBundleUseCase {
    PurchaseSettingsBundleResult get(PurchaseSettingsBundleQuery query);
}
