package com.mandi.api.v1.firm.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.DocumentType;
import com.mandi.domain.enums.Language;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.StockReceiptMode;

/**
 * The active firm's profile and settings.
 *
 * @param myRole        the caller's role; only OWNER may save
 * @param fyStartMonth  always 4 (April) in this version
 * @param financialYear the current financial year, e.g. 2026-27
 * @param numbering     the next number of each document series in the current financial year
 */
public record FirmSettingsResponse(UUID id, String name, String ownerName, String mobile, String email,
                                   String address, String city, String district, String state, String pincode,
                                   String businessInfo, StockReceiptMode stockReceiptMode,
                                   Language defaultBillLanguage, LocalDate goLiveDate, int fyStartMonth,
                                   LocalDate lockDate, MembershipRole myRole, List<Godown> godowns,
                                   List<FirmMandi> mandis, String financialYear, List<Numbering> numbering) {

    public record Godown(UUID id, String name, boolean isDefault) {
    }

    /** @param id the mandi's public id */
    public record FirmMandi(UUID id, String nameEn, String nameHi, boolean isDefault) {
    }

    /** @param next the next number, formatted, e.g. P/2026-27/0001 */
    public record Numbering(DocumentType type, String prefix, int nextNumber, String next) {
    }
}
