package com.mandi.application.service.ledger;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.out.JournalRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.domain.entity.ledger.JournalEntry;
import com.mandi.domain.entity.ledger.JournalLine;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.policy.BusinessCalendar;

/**
 * The only way into {@code journal_entries} / {@code journal_lines} (docs/architecture.md 3.4).
 *
 * <p>An entry has at least two lines, each a debit or a credit of more than zero in whole paise,
 * and total debits equal total credits. Farmer payable and Client receivable lines carry the party;
 * no other line does. The financial year comes from the date. Entries are never changed: a
 * cancellation posts the mirror entry, dated on the original date. A broken entry is a programming
 * error, refused with an exception, so the caller's transaction rolls back and nothing is saved.
 */
@Service
public class JournalPoster {

    public static final String FARMER_PAYABLE = "farmer_payable";
    public static final String CLIENT_RECEIVABLE = "client_receivable";
    private static final Set<String> PARTY_ACCOUNTS = Set.of(FARMER_PAYABLE, CLIENT_RECEIVABLE);

    /** One line: a debit or a credit on an account, with the party on a party account. */
    public record Line(long ledgerAccountId, Long partyId, BigDecimal debit, BigDecimal credit) {

        public static Line debit(long ledgerAccountId, Long partyId, BigDecimal amount) {
            return new Line(ledgerAccountId, partyId, amount, BigDecimal.ZERO);
        }

        public static Line credit(long ledgerAccountId, Long partyId, BigDecimal amount) {
            return new Line(ledgerAccountId, partyId, BigDecimal.ZERO, amount);
        }
    }

    private final JournalRepositoryPort journal;
    private final LedgerRepositoryPort ledger;

    JournalPoster(JournalRepositoryPort journal, LedgerRepositoryPort ledger) {
        this.journal = journal;
        this.ledger = ledger;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public JournalEntry post(long firmId, LocalDate date, JournalSourceType sourceType, long sourceId, String narration,
                             Long userId, List<Line> lines) {
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(sourceType, "sourceType");
        check(firmId, lines);
        JournalEntry entry = entry(firmId, date, sourceType, sourceId, narration, userId);
        for (Line l : lines) {
            entry.addLine(line(firmId, l.ledgerAccountId(), l.partyId(), paise(l.debit()), paise(l.credit())));
        }
        return journal.saveEntry(entry);
    }

    /** Posts the mirror of what the record posted, on the same date. */
    @Transactional(propagation = Propagation.MANDATORY)
    public JournalEntry reverse(long firmId, JournalSourceType sourceType, long sourceId, String narration, Long userId) {
        JournalEntry original = journal.findPosting(firmId, sourceType, sourceId)
                .orElseThrow(() -> new IllegalStateException("No journal entry for " + sourceType + " " + sourceId));
        JournalEntry mirror = entry(firmId, original.getEntryDate(), sourceType, sourceId, narration, userId);
        mirror.setReversesEntryId(original.getId());
        for (JournalLine l : original.getLines()) {
            mirror.addLine(line(firmId, l.getLedgerAccountId(), l.getPartyId(), l.getCredit(), l.getDebit()));
        }
        return journal.saveEntry(mirror);
    }

    private void check(long firmId, List<Line> lines) {
        if (lines == null || lines.size() < 2) {
            throw new IllegalArgumentException("A journal entry needs at least two lines");
        }
        BigDecimal debits = BigDecimal.ZERO;
        BigDecimal credits = BigDecimal.ZERO;
        for (Line l : lines) {
            BigDecimal d = paise(l.debit());
            BigDecimal c = paise(l.credit());
            if (d.signum() < 0 || c.signum() < 0 || (d.signum() > 0) == (c.signum() > 0)) {
                throw new IllegalArgumentException("Each line is a debit or a credit of more than zero: " + l);
            }
            debits = debits.add(d);
            credits = credits.add(c);
        }
        if (debits.compareTo(credits) != 0) {
            throw new IllegalArgumentException("Debits " + debits + " do not equal credits " + credits);
        }
        Set<Long> ids = lines.stream().map(Line::ledgerAccountId).collect(Collectors.toSet());
        Map<Long, LedgerAccount> accounts = ledger.findAccounts(firmId, ids).stream()
                .collect(Collectors.toMap(LedgerAccount::getId, Function.identity()));
        for (Line l : lines) {
            LedgerAccount account = accounts.get(l.ledgerAccountId());
            if (account == null) {
                throw new IllegalArgumentException("Account " + l.ledgerAccountId() + " is not the firm's");
            }
            boolean partyAccount = account.getSystemKey() != null && PARTY_ACCOUNTS.contains(account.getSystemKey());
            if (partyAccount != (l.partyId() != null)) {
                throw new IllegalArgumentException("The party goes on Farmer payable / Client receivable lines only: " + l);
            }
        }
    }

    private static JournalEntry entry(long firmId, LocalDate date, JournalSourceType sourceType, long sourceId,
                                      String narration, Long userId) {
        JournalEntry entry = new JournalEntry();
        entry.setFirmId(firmId);
        entry.setEntryDate(date);
        entry.setFinancialYear(BusinessCalendar.financialYearOf(date));
        entry.setSourceType(sourceType);
        entry.setSourceId(sourceId);
        entry.setNarration(narration);
        entry.setCreatedBy(userId);
        return entry;
    }

    private static JournalLine line(long firmId, long accountId, Long partyId, BigDecimal debit, BigDecimal credit) {
        JournalLine line = new JournalLine();
        line.setFirmId(firmId);
        line.setLedgerAccountId(accountId);
        line.setPartyId(partyId);
        line.setDebit(debit);
        line.setCredit(credit);
        return line;
    }

    /** Whole paise; an amount with finer precision is refused (it would round silently otherwise). */
    private static BigDecimal paise(BigDecimal amount) {
        if (amount == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }
}
