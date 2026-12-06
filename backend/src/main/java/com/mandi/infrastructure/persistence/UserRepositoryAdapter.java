package com.mandi.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.UserRepositoryPort;
import com.mandi.domain.entity.identity.User;
import com.mandi.infrastructure.persistence.jpa.UserCommandRepository;
import com.mandi.infrastructure.persistence.jpa.UserQueryRepository;

@Component
class UserRepositoryAdapter implements UserRepositoryPort {

    private final UserQueryRepository query;
    private final UserCommandRepository command;

    UserRepositoryAdapter(UserQueryRepository query, UserCommandRepository command) {
        this.query = query;
        this.command = command;
    }

    @Override
    public Optional<User> findById(long userId) {
        return query.findById(userId);
    }

    @Override
    public Optional<User> findByMobile(String mobile) {
        return query.findByMobile(mobile);
    }

    @Override
    public Optional<User> findByMobileForUpdate(String mobile) {
        return query.findByMobileForUpdate(mobile);
    }

    @Override
    public List<User> findAllById(Collection<Long> userIds) {
        return userIds.isEmpty() ? List.of() : query.findByIdIn(userIds);
    }

    @Override
    public User save(User user) {
        return command.save(user);
    }
}
