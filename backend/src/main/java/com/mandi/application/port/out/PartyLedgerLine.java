package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.mandi.domain.enums.JournalSourceType;

/**
 * One journal line carrying a party (Farmer payable or Client receivable), with the record that
 * posted it: the party's statement is made of these (PRD 10.2).
 *
 * @param reversal true for the mirror entry a cancellation posted
 */
public record PartyLedgerLine(long entryId, LocalDate entryDate, JournalSourceType sourceType, long sourceId,
                              boolean reversal, BigDecimal debit, BigDecimal credit) {
}
