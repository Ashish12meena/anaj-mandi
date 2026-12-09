package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ExpenseCategoriesResult;
import com.mandi.application.port.in.dto.ExpenseCategoriesQuery;

/** The firm's expense categories (PRD 15.2), active and deactivated. */
public interface ListExpenseCategoriesUseCase {

    ExpenseCategoriesResult list(ExpenseCategoriesQuery q);
}
