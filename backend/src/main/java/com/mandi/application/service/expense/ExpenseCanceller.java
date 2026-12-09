package com.mandi.application.service.expense;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.JournalRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.service.ledger.JournalPoster;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.enums.JournalSourceType;

/**
 * Undoing expenses (PRD 20.3), for an expense cancelled on its own and for the charge expenses of a
 * cancelled purchase or sale. The caller has locked the expense rows.
 *
 * <p>Each expense's entry is reversed on its date and the expense is marked cancelled. The payment
 * that paid it is cancelled too. A payment made with the expense ("paid now") has no entry of its
 * own: the expense's entry credited the account. A payment made later (PRD 15.3) has one, Dr
 * Expenses payable / Cr the account, and it is reversed on the payment's date.
 */
@Component
public class ExpenseCanceller {

    private final MoneyRepositoryPort money;
    private final JournalRepositoryPort entries;
    private final JournalPoster journal;
    private final PeriodGuard periods;

    ExpenseCanceller(MoneyRepositoryPort money, JournalRepositoryPort entries, JournalPoster journal, PeriodGuard periods) {
        this.money = money;
        this.entries = entries;
        this.journal = journal;
        this.periods = periods;
    }

    /** Refused (DATE_LOCKED) when an expense's date or its payment's date is in the locked period. */
    public void requireOpen(long firmId, Collection<Expense> expenses) {
        expenses.forEach(e -> periods.requireOpen(firmId, e.getExpenseDate()));
        payments(firmId, expenses).forEach(p -> periods.requireOpen(firmId, p.getPaymentDate()));
    }

    /** Cancels the active expenses among these, and their payments; call {@link #requireOpen} first. */
    public void cancel(long firmId, Collection<Expense> expenses, String reason, Long actor, Instant now) {
        List<Expense> active = expenses.stream().filter(Expense::isActive).toList();
        List<Payment> payments = payments(firmId, active);
        String narration = "Cancelled: " + reason;
        for (Expense e : active) {
            journal.reverse(firmId, JournalSourceType.EXPENSE, e.getId(), narration, actor);
            e.cancel(actor, now, reason);
            money.saveExpense(e);
        }
        for (Payment p : payments) {
            if (entries.findPosting(firmId, JournalSourceType.PAYMENT, p.getId()).isPresent()) {
                journal.reverse(firmId, JournalSourceType.PAYMENT, p.getId(), narration, actor);
            }
            p.cancel(actor, now, reason);
            money.savePayment(p);
        }
    }

    /** The active payments that paid these expenses. */
    private List<Payment> payments(long firmId, Collection<Expense> expenses) {
        List<Long> ids = expenses.stream().filter(Expense::isActive).map(Expense::getPaymentId)
                .filter(Objects::nonNull).distinct().toList();
        return ids.isEmpty() ? List.of() : money.findPayments(firmId, ids).stream().filter(Payment::isActive).toList();
    }
}
