package com.mandi.domain.policy;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Plain JUnit: no Spring context, runs in milliseconds. */
class BusinessCalendarTest {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    @ParameterizedTest
    @CsvSource({
            "2026-11-20, 2026-27",
            "2027-03-31, 2026-27",
            "2027-04-01, 2027-28",
            "2026-04-01, 2026-27",
            "2026-01-15, 2025-26",
            "2099-06-01, 2099-00",
            "2008-05-01, 2008-09"
    })
    void financialYearRunsAprilToMarch(LocalDate date, String expected) {
        assertThat(BusinessCalendar.financialYearOf(date)).isEqualTo(expected);
    }

    @Test
    void todayIsTheIndianDateNotTheUtcDate() {
        // 31 March 2027, 19:30 UTC = 1 April 2027, 01:00 IST -> new financial year in India
        Instant instant = Instant.parse("2027-03-31T19:30:00Z");

        LocalDate today = BusinessCalendar.today(instant, INDIA);

        assertThat(today).isEqualTo(LocalDate.of(2027, 4, 1));
        assertThat(BusinessCalendar.financialYearOf(today)).isEqualTo("2027-28");
    }
}
