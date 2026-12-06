package com.mandi.application.port.in.dto;

import java.util.UUID;

import com.mandi.domain.enums.ExpenseCategoryKey;

/**
 * An expense category to pick for a "paid by firm" charge.
 *
 * @param systemKey set on the 10 seeded categories (the frontend translates them); null on the firm's own
 */
public record ExpenseCategoryOptionResult(
        UUID id,
        String nameEn,
        String nameHi,
        ExpenseCategoryKey systemKey,
        boolean isActive) {
}
