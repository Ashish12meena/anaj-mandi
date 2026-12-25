package com.mandi.application.service.identity;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.mapper.IdentityResultMapper;
import com.mandi.application.port.in.GetCurrentUserUseCase;
import com.mandi.application.port.in.dto.CurrentUserQuery;
import com.mandi.application.port.in.dto.CurrentUserResult;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.UserRepositoryPort;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.identity.User;

@Service
class IdentityQueryService implements GetCurrentUserUseCase {

    private final UserRepositoryPort users;
    private final FirmRepositoryPort firms;

    IdentityQueryService(UserRepositoryPort users, FirmRepositoryPort firms) {
        this.users = users;
        this.firms = firms;
    }

    /** A user deactivated since logging in is treated as logged out. */
    @Override
    @Transactional(readOnly = true)
    public CurrentUserResult get(CurrentUserQuery query) {
        User user = users.findById(query.userId())
                .filter(User::isActive)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.UNAUTHORIZED));
        return IdentityResultMapper.toCurrentUser(user, firms.findOpenableFirms(user.getId()), query.activeFirmId(),
                firmId -> firms.findPermissions(firmId, user.getId()));
    }
}
