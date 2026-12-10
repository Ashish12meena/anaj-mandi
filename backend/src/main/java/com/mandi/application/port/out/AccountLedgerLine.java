package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.mandi.domain.enums.JournalSourceType;

/**
 * One journal line on a ledger account (a cash or bank book), with the record that posted it.
 *
 * @param reversal true for the mirror entry a cancellation posted
 */
public record AccountLedgerLine(long entryId, LocalDate entryDate, JournalSourceType sourceType, long sourceId,
                                boolean reversal, BigDecimal debit, BigDecimal credit) {
}
