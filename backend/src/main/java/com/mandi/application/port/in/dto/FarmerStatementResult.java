package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.JournalSourceType;

/**
 * A farmer's ledger (PRD 10.2): every journal entry that changed what the firm owes them, oldest
 * first. A cancellation shows as its own entry on the original's date, the other way.
 *
 * @param balance what the firm owes the farmer now (negative = the farmer holds an advance)
 */
public record FarmerStatementResult(UUID farmerId, BigDecimal balance, List<Entry> entries) {

    /**
     * @param source    what posted it: PURCHASE, PAYMENT, OPENING_BALANCE_ENTRY, FARMER_ADJUSTMENT_REQUEST
     * @param cancelled true for the entry a cancellation posted
     * @param ref       the bill or voucher number (null for an opening balance)
     * @param lotRef    a purchase's Boli Parchi No. (null for anything else)
     * @param sourceId  the record's id, to link to it
     * @param change    + the firm owes more, - less
     */
    public record Entry(LocalDate date, JournalSourceType source, boolean cancelled, String ref, String lotRef, UUID sourceId,
                        BigDecimal change) {
    }
}
