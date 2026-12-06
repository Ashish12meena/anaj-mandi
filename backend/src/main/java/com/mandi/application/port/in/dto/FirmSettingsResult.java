package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.Language;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.StockReceiptMode;

/**
 * The active firm as the settings screen and every bill need it.
 *
 * @param myRole        the reader's role (the screen offers Save to owners only)
 * @param financialYear the current one, e.g. 2026-27 (numbering is per financial year)
 */
public record FirmSettingsResult(UUID id, String name, String ownerName, String mobile, String email, String address,
                                 String city, String district, String state, String pincode, String businessInfo,
                                 StockReceiptMode stockReceiptMode, Language defaultBillLanguage, LocalDate goLiveDate,
                                 int fyStartMonth, LocalDate lockDate, MembershipRole myRole,
                                 List<GodownOptionResult> godowns, List<FirmMandiOptionResult> mandis,
                                 String financialYear, List<DocumentNumberResult> numbering) {
}
