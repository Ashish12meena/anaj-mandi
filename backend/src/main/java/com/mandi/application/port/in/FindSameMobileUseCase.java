package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SameMobileQuery;
import com.mandi.application.port.in.dto.SameMobileResult;

/**
 * Farmers and clients of the firm that already use a mobile number, for the duplicate warning
 * shown before saving (PRD 7.3: a warning, never a block). Each action needs its permission.
 */
public interface FindSameMobileUseCase {

    SameMobileResult find(SameMobileQuery query);
}
