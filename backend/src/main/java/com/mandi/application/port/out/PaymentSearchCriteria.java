package com.mandi.application.port.out;

import java.time.LocalDate;

import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.RecordStatus;

/**
 * Filters of a payment register (PRD 19.2); a null filter is not applied. {@code search} matches
 * the party's name or the voucher number, ignoring case.
 *
 * @param page 0-based
 */
public record PaymentSearchCriteria(PaymentKind kind, LocalDate from, LocalDate to, Long partyId, String search,
                                    Long moneyAccountId, PaymentMode mode, RecordStatus status, int page, int size) {
}
