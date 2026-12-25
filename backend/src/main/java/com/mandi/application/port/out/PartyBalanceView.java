package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * What the journal says about one party: the sum of credits minus debits on the lines that carry
 * the party (Farmer payable lines for a farmer, Client receivable lines for a client; db/migration/V1_05__ledger.sql),
 * and the date of the latest entry.
 *
 * @param creditMinusDebit for a farmer, what the firm owes them (negative = advance)
 */
public record PartyBalanceView(Long partyId, BigDecimal creditMinusDebit, LocalDate lastEntryOn) {
}
