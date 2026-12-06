package com.mandi.infrastructure.persistence.jpa;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.identity.User;

/** Reads from {@code users}. */
public interface UserQueryRepository extends Repository<User, Long> {

    Optional<User> findById(Long id);

    Optional<User> findByMobile(String mobile);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.mobile = :mobile")
    Optional<User> findByMobileForUpdate(@Param("mobile") String mobile);
}
