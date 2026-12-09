package com.mandi.api.v1.expense.dto.response;

import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.ExpenseCategoryKey;

/** The firm's expense categories: the seeded ones in order, then the firm's own by name. */
public record ExpenseCategoriesResponse(List<Category> categories) {

    /** @param systemKey set on the seeded categories (the frontend translates them) */
    public record Category(UUID id, String nameEn, String nameHi, ExpenseCategoryKey systemKey, boolean isActive) {
    }
}
