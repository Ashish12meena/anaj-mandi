package com.mandi.application.mapper;

import java.util.List;
import java.util.UUID;

import com.mandi.application.port.in.dto.CurrentUserResult;
import com.mandi.application.port.in.dto.UserFirmResult;
import com.mandi.application.port.out.UserFirmView;
import com.mandi.domain.entity.identity.User;

/** User + firms -> {@link CurrentUserResult}. Internal ids stop here. */
public final class IdentityResultMapper {

    private IdentityResultMapper() {
    }

    /** {@code activeFirmId}: internal id from the session; kept only if the user can still open that firm. */
    public static CurrentUserResult toCurrentUser(User user, List<UserFirmView> firms, Long activeFirmId) {
        UUID active = firms.stream()
                .filter(f -> f.firmId().equals(activeFirmId))
                .map(UserFirmView::publicId)
                .findFirst()
                .orElse(null);
        List<UserFirmResult> firmResults = firms.stream()
                .map(f -> new UserFirmResult(f.publicId(), f.name(), f.city(), f.role()))
                .toList();
        return new CurrentUserResult(user.getName(), user.getMobile(), user.getEmail(), user.getAlternateMobile(), user.getCity(),
                user.getState(), user.getAddress(), user.getPreferredLanguage(),
                firmResults, active);
    }
}
