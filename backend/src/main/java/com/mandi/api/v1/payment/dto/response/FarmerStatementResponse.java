package com.mandi.api.v1.payment.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.JournalSourceType;

/**
 * A farmer's ledger, oldest first. {@code balance}: what the firm owes the farmer now (negative =
 * advance). Each entry's {@code change}: + the firm owes more, - less; {@code cancelled}: the entry
 * a cancellation posted (on the original's date); {@code lotRef}: a purchase's Boli Parchi No.
 */
public record FarmerStatementResponse(UUID farmerId, String balance, List<Entry> entries) {

    public record Entry(LocalDate date, JournalSourceType source, boolean cancelled, String ref, String lotRef, UUID sourceId,
                        String change) {
    }
}
