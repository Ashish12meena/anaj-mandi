package com.mandi.application.service.ledger;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mandi.application.port.out.JournalRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.enums.JournalSourceType;

/** docs/architecture.md 9: a broken entry is refused and nothing is saved. */
class JournalPosterTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 7);
    private static final long CASH = 1;
    private static final long FARMER_PAYABLE = 2;

    private final JournalRepositoryPort journal = mock(JournalRepositoryPort.class);
    private final LedgerRepositoryPort ledger = mock(LedgerRepositoryPort.class);
    private final JournalPoster poster = new JournalPoster(journal, ledger);

    @BeforeEach
    void accounts() {
        List<LedgerAccount> accounts = List.of(account(CASH, null), account(FARMER_PAYABLE, "farmer_payable"));
        when(ledger.findAccounts(anyLong(), anyCollection())).thenReturn(accounts);
    }

    @Test
    void debitsMustEqualCredits() {
        refused(List.of(JournalPoster.Line.debit(CASH, null, new BigDecimal("100")),
                JournalPoster.Line.credit(FARMER_PAYABLE, 9L, new BigDecimal("99"))));
    }

    @Test
    void atLeastTwoLinesEachOneSided() {
        refused(List.of(JournalPoster.Line.debit(CASH, null, new BigDecimal("100"))));
        refused(List.of(new JournalPoster.Line(CASH, null, new BigDecimal("100"), new BigDecimal("100")),
                JournalPoster.Line.credit(FARMER_PAYABLE, 9L, new BigDecimal("0"))));
    }

    @Test
    void thePartyGoesOnPartyAccountsOnly() {
        refused(List.of(JournalPoster.Line.debit(CASH, 9L, new BigDecimal("100")),
                JournalPoster.Line.credit(FARMER_PAYABLE, 9L, new BigDecimal("100"))));
        refused(List.of(JournalPoster.Line.debit(CASH, null, new BigDecimal("100")),
                JournalPoster.Line.credit(FARMER_PAYABLE, null, new BigDecimal("100"))));
    }

    @Test
    void wholePaiseOnly() {
        assertThatThrownBy(() -> poster.post(7, DAY, JournalSourceType.OPENING_BALANCE_ENTRY, 1, null, 1L,
                List.of(JournalPoster.Line.debit(CASH, null, new BigDecimal("100.005")),
                        JournalPoster.Line.credit(FARMER_PAYABLE, 9L, new BigDecimal("100.005")))))
                .isInstanceOf(ArithmeticException.class);
        verify(journal, never()).saveEntry(any());
    }

    private void refused(List<JournalPoster.Line> lines) {
        assertThatThrownBy(() -> poster.post(7, DAY, JournalSourceType.OPENING_BALANCE_ENTRY, 1, null, 1L, lines))
                .isInstanceOf(IllegalArgumentException.class);
        verify(journal, never()).saveEntry(any());
    }

    private static LedgerAccount account(long id, String systemKey) {
        LedgerAccount account = mock(LedgerAccount.class);
        when(account.getId()).thenReturn(id);
        when(account.getSystemKey()).thenReturn(systemKey);
        return account;
    }
}
