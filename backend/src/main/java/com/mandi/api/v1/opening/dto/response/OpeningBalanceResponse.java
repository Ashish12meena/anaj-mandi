package com.mandi.api.v1.opening.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.ExpenseCategoryKey;
import com.mandi.domain.enums.OpeningEntryType;
import com.mandi.domain.enums.RecordStatus;

/**
 * One opening balance; only the reference of its type is set.
 *
 * @param amount     signed, as entered; for stock, the value (quantity x cost)
 * @param stockShort a stock entry no longer all in the godown: it cannot be cancelled
 */
public record OpeningBalanceResponse(UUID id, OpeningEntryType type, LocalDate asOfDate, String amount, RecordStatus status,
                                     Ref moneyAccount, PartyRef party, Ref godown, CropRef crop, CategoryRef category,
                                     String quantityKg, Integer bagCount, String costPerKg, String payeeName,
                                     String notes, Instant createdAt, Instant cancelledAt, String cancelReason,
                                     boolean stockShort) {

    public record Ref(UUID id, String name) {
    }

    public record PartyRef(UUID id, String name, String villageCity) {
    }

    public record CropRef(UUID id, String nameEn, String nameHi) {
    }

    /** Seeded categories are translated from {@code key}. */
    public record CategoryRef(UUID id, String nameEn, String nameHi, ExpenseCategoryKey key) {
    }
}
