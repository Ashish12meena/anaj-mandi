package com.mandi.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.mandi.domain.entity.ledger.ExpenseCategory;

/** Reads from {@code expense_categories}. */
public interface ExpenseCategoryQueryRepository extends Repository<ExpenseCategory, Long> {

    List<ExpenseCategory> findByFirmIdOrderByNameEnAscIdAsc(Long firmId);

    Optional<ExpenseCategory> findByFirmIdAndPublicId(Long firmId, UUID publicId);
}
