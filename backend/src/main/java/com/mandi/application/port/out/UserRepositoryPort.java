package com.mandi.application.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.mandi.domain.entity.identity.User;

/** Users (db/migration/V1_01__identity.sql). Not firm-owned: login happens before a firm is chosen. */
public interface UserRepositoryPort {

    Optional<User> findById(long userId);

    /** {@code mobile} already normalised ({@code +919876543210}). */
    Optional<User> findByMobile(String mobile);

    /** Same, with a row lock held to the end of the transaction (failed-login count, registration). */
    Optional<User> findByMobileForUpdate(String mobile);

    List<User> findAllById(Collection<Long> userIds);

    User save(User user);
}
