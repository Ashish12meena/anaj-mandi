package com.mandi.domain.policy;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Dates of effective-dated settings rules (PRD 5.4, 5.8, 20.4; Data Model 5.8). Pure functions.
 *
 * <p>A rule is never edited: a change ends the old rule and a new one starts. When the new rule
 * starts on date D, the old rule's last day is D - 1. If the old rule itself starts on D it never
 * applied on its own, so it is replaced: marked inactive. A date before the old rule's start is
 * refused, because the two rules would then cover the same days.
 */
public final class RuleDates {

    /** What happens to the current rule when the next one starts on a given date. */
    public enum Succession {
        /** The old rule ends the day before. */
        CLOSE,
        /** Same start date: the old rule is replaced (inactive), the new one takes its place. */
        REPLACE,
        /** The date is before the old rule starts: refused. */
        BEFORE_START
    }

    private RuleDates() {
    }

    public static Succession succession(LocalDate ruleFrom, LocalDate nextFrom) {
        Objects.requireNonNull(ruleFrom, "ruleFrom");
        Objects.requireNonNull(nextFrom, "nextFrom");
        if (nextFrom.isBefore(ruleFrom)) {
            return Succession.BEFORE_START;
        }
        return nextFrom.isEqual(ruleFrom) ? Succession.REPLACE : Succession.CLOSE;
    }

    /** The last day of a rule that is followed by one starting on {@code nextFrom}. */
    public static LocalDate lastDayBefore(LocalDate nextFrom) {
        return nextFrom.minusDays(1);
    }

    /** A rule dated {@code from} to {@code to} (null = open-ended) applies on {@code date}. */
    public static boolean inForce(LocalDate from, LocalDate to, LocalDate date) {
        Objects.requireNonNull(date, "date");
        return from != null && !from.isAfter(date) && (to == null || !to.isBefore(date));
    }

    /** Books locked up to {@code lockDate} (inclusive): nothing dated on or before it may change. */
    public static boolean locked(LocalDate lockDate, LocalDate date) {
        Objects.requireNonNull(date, "date");
        return lockDate != null && !date.isAfter(lockDate);
    }
}
