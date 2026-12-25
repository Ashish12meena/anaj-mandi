package com.mandi.domain.policy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Month;
import java.time.ZoneId;
import java.util.Objects;

/**
 * Business dates (PRD 18, 20.4; Data Model 1.3). Pure functions: no clock, no Spring.
 *
 * <ul>
 *   <li>"Today" is the calendar date in the firm's business time zone (India), never the
 *       server's zone: at 01:00 IST on 1 April the UTC date is still 31 March.</li>
 *   <li>The financial year runs April-March and is written {@code "2026-27"}.</li>
 * </ul>
 */
public final class BusinessCalendar {

    public static final Month FINANCIAL_YEAR_START = Month.APRIL;

    private BusinessCalendar() {
    }

    /** The business date at {@code now} in {@code zone}. */
    public static LocalDate today(Instant now, ZoneId zone) {
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(zone, "zone");
        return LocalDate.ofInstant(now, zone);
    }

    /** {@code 2026-11-20 -> "2026-27"}, {@code 2027-03-31 -> "2026-27"}, {@code 2027-04-01 -> "2027-28"}. */
    public static String financialYearOf(LocalDate date) {
        Objects.requireNonNull(date, "date");
        int startYear = financialYearStart(date).getYear();
        int endYear = (startYear + 1) % 100;
        return startYear + "-" + (endYear < 10 ? "0" + endYear : String.valueOf(endYear));
    }

    /** The 1 April that starts the financial year of {@code date}: {@code 2027-03-31 -> 2026-04-01}. */
    public static LocalDate financialYearStart(LocalDate date) {
        Objects.requireNonNull(date, "date");
        int year = date.getMonthValue() >= FINANCIAL_YEAR_START.getValue() ? date.getYear() : date.getYear() - 1;
        return LocalDate.of(year, FINANCIAL_YEAR_START, 1);
    }
}
