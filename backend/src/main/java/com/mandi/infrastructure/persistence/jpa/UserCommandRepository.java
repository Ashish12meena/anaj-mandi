package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.identity.User;

/** Writes to {@code users}. */
public interface UserCommandRepository extends JpaRepository<User, Long> {
}
