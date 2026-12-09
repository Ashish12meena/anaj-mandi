package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SaleSettingsQuery;
import com.mandi.application.port.in.dto.SaleSettingsResult;

/** The sale charges in force and the stock a new sale is checked and costed against (PRD 14.2-14.4). */
public interface GetSaleSettingsUseCase {
    SaleSettingsResult get(SaleSettingsQuery query);
}
