package com.mandi.application.port.in.dto;

import java.util.List;

/** The firm's expense categories, the seeded ones first in their order, then the firm's own by name. */
public record ExpenseCategoriesResult(List<ExpenseCategoryOptionResult> categories) {
}
