package com.mandi.infrastructure.persistence.jpa;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.firm.Firm;

/** Reads of {@code firms} that need a row lock. */
public interface FirmQueryRepository extends Repository<Firm, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Firm f where f.id = :id")
    Optional<Firm> lockById(@Param("id") Long id);
}
