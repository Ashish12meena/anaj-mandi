package com.mandi.application.mapper;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.LongFunction;

import com.mandi.application.port.in.dto.CurrentUserResult;
import com.mandi.application.port.in.dto.UserFirmResult;
import com.mandi.application.port.out.UserFirmView;
import com.mandi.domain.entity.identity.User;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.Permission;

/** User + firms -> {@link CurrentUserResult}. Internal ids stop here. */
public final class IdentityResultMapper {

    private IdentityResultMapper() {
    }

    /**
     * {@code activeFirmId}: internal id from the session; kept only if the user can still open that firm.
     * {@code staffTicks} gives the ticks of a staff member in that firm; an owner has every permission.
     */
    public static CurrentUserResult toCurrentUser(User user, List<UserFirmView> firms, Long activeFirmId,
                                                  LongFunction<Set<Permission>> staffTicks) {
        UserFirmView active = firms.stream().filter(f -> f.firmId().equals(activeFirmId)).findFirst().orElse(null);
        Set<Permission> permissions = active == null ? Set.of()
                : active.role() == MembershipRole.OWNER ? EnumSet.allOf(Permission.class) : staffTicks.apply(active.firmId());
        List<UserFirmResult> firmResults = firms.stream()
                .map(f -> new UserFirmResult(f.publicId(), f.name(), f.city(), f.role()))
                .toList();
        return new CurrentUserResult(user.getName(), user.getMobile(), user.getEmail(), user.getAlternateMobile(), user.getCity(),
                user.getState(), user.getAddress(), user.getPreferredLanguage(),
                firmResults, active == null ? null : active.publicId(), permissions);
    }
}
