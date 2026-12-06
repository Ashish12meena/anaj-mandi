package com.mandi.domain.policy;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.mandi.domain.policy.RuleDates.Succession;

class RuleDatesTest {

    private static final LocalDate START = LocalDate.of(2026, 11, 1);

    @Test
    void aLaterDateClosesTheRuleTheDayBefore() {
        assertThat(RuleDates.succession(START, LocalDate.of(2026, 12, 6))).isEqualTo(Succession.CLOSE);
        assertThat(RuleDates.lastDayBefore(LocalDate.of(2026, 12, 6))).isEqualTo(LocalDate.of(2026, 12, 5));
        // across a month and a year
        assertThat(RuleDates.lastDayBefore(LocalDate.of(2027, 1, 1))).isEqualTo(LocalDate.of(2026, 12, 31));
    }

    @Test
    void theSameDateReplacesTheRule() {
        assertThat(RuleDates.succession(START, START)).isEqualTo(Succession.REPLACE);
    }

    @Test
    void anEarlierDateIsRefused() {
        assertThat(RuleDates.succession(START, START.minusDays(1))).isEqualTo(Succession.BEFORE_START);
    }

    @Test
    void theLockDateItselfIsLocked() {
        LocalDate lock = LocalDate.of(2026, 11, 30);
        assertThat(RuleDates.locked(lock, lock)).isTrue();
        assertThat(RuleDates.locked(lock, lock.minusDays(10))).isTrue();
        assertThat(RuleDates.locked(lock, lock.plusDays(1))).isFalse();
        assertThat(RuleDates.locked(null, lock)).isFalse();
    }
}
