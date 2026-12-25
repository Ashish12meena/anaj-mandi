package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Filters of the expense register; null ones are not applied. {@code search} matches the payee,
 * the description, the voucher number or the related purchase or sale number.
 *
 * @param moneyAccountId the account it was paid from
 * @param page           1-based; default 1
 * @param size           default 50, at most 200
 * @param export every row that matches instead of a page (ExportRows); needs the export permission too
 */
public record ExpensesQuery(Long firmId, Long actorUserId, LocalDate from, LocalDate to, UUID categoryId, String search,
                            UUID moneyAccountId, State state, Integer page, Integer size, boolean export) {

    /** Paid and unpaid are active expenses; cancelled ones are neither. */
    public enum State { PAID, UNPAID, CANCELLED }
}
