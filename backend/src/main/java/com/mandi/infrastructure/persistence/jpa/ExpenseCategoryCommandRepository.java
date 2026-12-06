package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.ledger.ExpenseCategory;

/** Writes to {@code expense_categories}. */
public interface ExpenseCategoryCommandRepository extends JpaRepository<ExpenseCategory, Long> {
}
