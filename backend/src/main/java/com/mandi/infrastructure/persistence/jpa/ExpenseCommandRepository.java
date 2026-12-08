package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.money.Expense;

/** Writes to {@code expenses}. */
public interface ExpenseCommandRepository extends JpaRepository<Expense, Long> {
}
